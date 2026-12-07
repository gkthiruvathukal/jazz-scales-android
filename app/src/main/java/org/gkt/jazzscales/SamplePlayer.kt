package org.gkt.jazzscales

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import kotlin.math.max
import kotlin.math.pow

/**
 * A small sampler + sequencer. Each [Instrument] is a sparse set of recorded notes (see [SampleBank]);
 * other pitches are made by resampling the nearest one. Notes other than the piano's end at their
 * duration with a short release, so horns and basses stay articulate. Note timing is driven by the
 * audio sample clock (not by timers), so it stays steady.
 */
class SamplePlayer(context: Context) {
    private companion object {
        const val SAMPLE_RATE = 44100
        const val BLOCK = 512
        const val MAX_VOICES = 24
        const val PAUSE_FADE_SECONDS = 0.08f
    }

    private class Voice(
        val data: ShortArray, val rate: Double, val gain: Float, var delay: Int,
        val gate: Int,    // frames the note is held before it starts to release (Int.MAX_VALUE: never)
        val release: Int, // frames of the fade-out after the gate
    ) {
        var pos = 0.0
        var age = 0
        var finished = false
        val done get() = finished || pos >= data.size - 1
    }

    @Volatile var bpm: Int = 96
    @Volatile var loop: Boolean = true

    /**
     * Long:short ratio of each eighth-note pair (1.0 = straight, 2.0 = triplet feel, 3.0 = dotted).
     * The off-beat lands at ratio/(ratio+1) of the beat. Like the web app, accent and down-beat
     * level apply only when swung. Read on every note, so changes take effect while playing.
     */
    @Volatile var swingRatio: Double = 1.0
    /** Playback-only transposition in semitones (octave control x 12). The notation never changes. */
    @Volatile var transpose: Int = 0
    /** Extra MIDI velocity on the off-beat note when swung. */
    @Volatile var accent: Int = 20
    /** MIDI velocity of the down-beat note when swung. */
    @Volatile var downbeat: Int = 100

    /** While true the sound fades out and the sequencer holds its place; clear it to resume. */
    @Volatile var paused: Boolean = false
        private set

    /** The sound to play. Call [prepare] after setting it so the next Play starts at once. */
    @Volatile var instrument: Instrument = INSTRUMENTS.first()

    private val loader = SampleLoader(context.applicationContext)
    private val banks = object : LinkedHashMap<String, SampleBank>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SampleBank>) = size > 2
    }

    /** Decoded samples for [inst], loading them on first use. Keeps the two most recent in memory. */
    @Synchronized private fun bankFor(inst: Instrument, onProgress: (Float) -> Unit = {}): SampleBank =
        banks.getOrPut(inst.id) { loader.load(inst, onProgress) }

    /** Loads [inst] if needed. Blocks, so call it off the main thread. */
    fun prepare(inst: Instrument, onProgress: (Float) -> Unit) {
        bankFor(inst, onProgress)
    }

    private var thread: Thread? = null
    @Volatile private var running = false

    val isPlaying get() = running

    /** Play [midiNotes] as eighth notes. [onNote] gets the index of each note as it reaches the output. */
    fun play(midiNotes: List<Int>, onNote: (Int) -> Unit, onFinished: () -> Unit) {
        stop()
        paused = false
        running = true
        thread = Thread({
            try {
                render(midiNotes, onNote)
            } finally {
                running = false
                onFinished()
            }
        }, "piano-render").also {
            it.priority = Thread.MAX_PRIORITY
            it.start()
        }
    }

    fun pause() { paused = true }

    fun resume() { paused = false }

    fun stop() {
        running = false
        paused = false
        thread?.join(500)
        thread = null
    }

    private fun render(midiNotes: List<Int>, onNote: (Int) -> Unit) {
        val inst = instrument // fixed for this run
        val bank = bankFor(inst)
        if (bank.samples.isEmpty() || midiNotes.isEmpty()) return
        val releaseFrames = ((inst.releaseSeconds ?: 0.0) * SAMPLE_RATE).toInt().coerceAtLeast(1)

        val minBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(max(minBuf, BLOCK * 2 * 2))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .build()

        val voices = ArrayList<Voice>()
        val mix = FloatArray(BLOCK)
        val out = ShortArray(BLOCK)
        var frame = 0L
        var nextStart = 0L
        var nextIdx = 0
        var scheduling = true
        var gain = 1f // pause fade: ramps to 0 when paused, back to 1 on resume
        val fadeStep = 1f / (PAUSE_FADE_SECONDS * SAMPLE_RATE)
        val silence = ShortArray(BLOCK)

        // Notes are mixed ahead of what is heard, so each highlight waits until its first frame plays.
        val pending = NoteQueue()
        val timestamp = AudioTimestamp()

        track.play()
        try {
            while (running) {
                val blockEnd = frame + BLOCK
                val isPaused = paused
                if (isPaused) {
                    nextStart += BLOCK // hold the schedule so resuming continues in place
                    if (gain <= 0f) { // fully faded: freeze voices and write silence
                        track.write(silence, 0, BLOCK)
                        frame = blockEnd
                        pending.release(audibleFrame(track, timestamp, frame), onNote)
                        continue
                    }
                }
                while (!isPaused && scheduling && nextStart < blockEnd) {
                    val idx = nextIdx
                    val midi = (midiNotes[idx] + transpose).coerceIn(0, 127)
                    val base = bank.nearest(midi)
                    val sample = bank.samples.getValue(base)
                    val ratio = swingRatio // read once so a live change can't split a pair
                    val velocity = noteVelocity(idx, ratio, accent, downbeat)
                    val noteFrames = (advanceFraction(idx, midiNotes.size, ratio) * 60.0 / bpm * SAMPLE_RATE).toLong()
                    if (voices.size >= MAX_VOICES) voices.removeAt(0)
                    voices += Voice(
                        sample.data, 2.0.pow((midi - base) / 12.0) * sample.rateFactor,
                        0.6f * velocity / BASE_VELOCITY * bank.gain, (nextStart - frame).toInt(),
                        gate = if (inst.releaseSeconds == null) Int.MAX_VALUE else noteFrames.toInt(),
                        release = releaseFrames,
                    )
                    pending.add(nextStart, idx)
                    nextIdx++
                    if (nextIdx == midiNotes.size) {
                        if (loop) nextIdx = 0 else scheduling = false
                    }
                    nextStart += noteFrames
                }

                mix.fill(0f)
                val it = voices.iterator()
                while (it.hasNext()) {
                    val v = it.next()
                    for (i in v.delay until BLOCK) {
                        val p = v.pos.toInt()
                        if (p >= v.data.size - 1) break
                        val env = releaseGain(v.age, v.gate, v.release)
                        if (env <= 0f) { v.finished = true; break }
                        val f = (v.pos - p).toFloat()
                        mix[i] += (v.data[p] * (1 - f) + v.data[p + 1] * f) * v.gain * env / 32768f
                        v.pos += v.rate
                        v.age++
                    }
                    v.delay = 0
                    if (v.done) it.remove()
                }
                val target = if (isPaused) 0f else 1f
                for (i in 0 until BLOCK) {
                    gain = if (gain < target) minOf(target, gain + fadeStep) else maxOf(target, gain - fadeStep)
                    out[i] = (mix[i] * gain).coerceIn(-1f, 1f).times(32767f).toInt().toShort()
                }
                track.write(out, 0, BLOCK)
                frame = blockEnd
                pending.release(audibleFrame(track, timestamp, frame), onNote)

                if (!scheduling && voices.isEmpty()) break
            }
        } finally {
            track.stop()
            track.release()
        }
    }

    /**
     * The frame being heard now: the last presentation timestamp carried forward to the present, which
     * includes output latency. Until the device reports one, the playback head position.
     */
    private fun audibleFrame(track: AudioTrack, timestamp: AudioTimestamp, written: Long): Long {
        val frame = if (track.getTimestamp(timestamp)) {
            timestamp.framePosition + (System.nanoTime() - timestamp.nanoTime) * SAMPLE_RATE / 1_000_000_000L
        } else {
            track.playbackHeadPosition.toLong() and 0xffffffffL
        }
        return frame.coerceIn(0L, written)
    }
}
