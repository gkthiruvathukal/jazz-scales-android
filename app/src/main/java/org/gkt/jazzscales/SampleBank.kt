package org.gkt.jazzscales

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** One decoded note: mono 16-bit PCM, and its sample rate relative to the 44.1 kHz output. */
class Sample(val data: ShortArray, val rateFactor: Double)

/** The samples of one instrument, keyed by the MIDI note they were recorded at, plus a loudness gain. */
class SampleBank(val samples: Map<Int, Sample>, val gain: Float) {
    val notes: List<Int> = samples.keys.sorted()
    fun nearest(midi: Int): Int = notes.minBy { kotlin.math.abs(it - midi) }
}

/** Loads the piano (raw PCM) and the other instruments (Ogg Vorbis) from the app's assets. */
class SampleLoader(private val context: Context) {
    /** [onProgress] gets the fraction decoded, 0 to 1; the piano needs no decoding and reports nothing. */
    fun load(instrument: Instrument, onProgress: (Float) -> Unit = {}): SampleBank =
        if (instrument.isPiano) loadPiano() else loadOgg(instrument, onProgress)

    private fun loadPiano(): SampleBank {
        val samples = (context.assets.list("piano") ?: emptyArray()).associate { name ->
            val bytes = context.assets.open("piano/$name").use { it.readBytes() }
            val shorts = ShortArray(bytes.size / 2)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
            name.removeSuffix(".pcm").toInt() to Sample(shorts, 1.0)
        }
        return SampleBank(samples, 1f) // the reference level the others are matched to
    }

    private fun loadOgg(instrument: Instrument, onProgress: (Float) -> Unit): SampleBank {
        val dir = "instruments/${instrument.id}"
        val names = context.assets.list(dir) ?: emptyArray()
        val decoded = names.withIndex().associate { (i, name) ->
            val (pcm, rate) = decodeOgg("$dir/$name")
            onProgress((i + 1f) / names.size)
            name.removeSuffix(".ogg").toInt() to Sample(pcm, rate / 44100.0)
        }
        val samples = decoded.filterValues { !isSilent(it.data) }
        val rms = samples.values.map { s ->
            val n = minOf(s.data.size, (s.rateFactor * 44100 * 0.5).toInt())
            if (n == 0) 0.0 else sqrt((0 until n).sumOf { (s.data[it] / 32768.0).let { v -> v * v } } / n)
        }.sorted()
        val median = if (rms.isEmpty()) 0.0 else rms[rms.size / 2]
        val peak = samples.values.maxOf { s -> s.data.maxOf { kotlin.math.abs(it.toInt()) } } / 32768.0
        val g = loudnessGain(median, peak)
        return SampleBank(samples, g.toFloat())
    }

    /** Decodes an Ogg Vorbis asset to mono 16-bit PCM; returns the samples and their sample rate. */
    private fun decodeOgg(path: String): Pair<ShortArray, Int> {
        val extractor = MediaExtractor()
        context.assets.openFd(path).use { extractor.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
        extractor.selectTrack(0)
        val format = extractor.getTrackFormat(0)
        val codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(format, null, null, 0)
        codec.start()

        var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var out = ShortArray(rate * 4)
        var n = 0
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        try {
            while (!outputDone) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val size = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                when (val o = codec.dequeueOutputBuffer(info, 10_000)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = codec.outputFormat
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    MediaCodec.INFO_TRY_AGAIN_LATER -> {}
                    else -> if (o >= 0) {
                        val buf = codec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val frames = info.size / 2 / channels
                        if (n + frames > out.size) out = out.copyOf(maxOf(out.size * 2, n + frames))
                        for (f in 0 until frames) { // average the channels down to mono
                            var sum = 0
                            for (c in 0 until channels) sum += buf.get()
                            out[n++] = (sum / channels).toShort()
                        }
                        codec.releaseOutputBuffer(o, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
        } finally {
            codec.stop()
            codec.release()
            extractor.release()
        }
        return out.copyOf(n) to rate
    }
}
