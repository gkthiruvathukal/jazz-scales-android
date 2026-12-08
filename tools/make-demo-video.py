#!/usr/bin/env python3
"""Record a captioned demo video of Jazz Scales, with sound, from an Android emulator.

    tools/make-demo-video.py                        # 30 seconds -> build/demo/jazz-scales-demo.mp4
    tools/make-demo-video.py --duration 180 --output ~/Desktop/demo.mp4   # every feature
    tools/make-demo-video.py --duration 90 --list   # show which scenes fit, without recording

Needs: adb and an emulator (one is started, hidden, if none is running), scrcpy 2.0 or newer,
ffmpeg, ImageMagick, and a JDK + Android SDK if the app has to be built (no --apk).

It UNINSTALLS and reinstalls the app on the emulator, so the app's saved settings there are lost.
It only ever touches emulators, never a phone.
"""
import argparse
import functools
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PKG = "org.gkt.jazzscales"
FONTS = [
    "/System/Library/Fonts/Supplemental/Arial Unicode.ttf",  # macOS
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",       # Debian/Ubuntu
]


PHRASE = 5.5  # seconds: one 16-note phrase at the default tempo (5 s), plus a breath


# --- Scenes -------------------------------------------------------------------------------------
# Listed in the order they appear. `priority` decides which fit in a given duration (1 first): 1-15
# are one scene per feature (all of them fit in 180 s), 16 and up are further examples. `setup` is
# the seconds the scene spends tapping, measured on an emulator; `least`
# is the shortest worthwhile time on screen after that (never less than PHRASE where something plays);
# `weight` shares out any spare time.

class Scene:
    def __init__(self, priority, setup, least, weight, title, subtitle, action, audible=True):
        self.priority, self.setup, self.least, self.weight = priority, setup, least, weight
        self.title, self.subtitle, self.action, self.audible = title, subtitle, action, audible
        if audible:
            self.least = max(least, PHRASE)  # whatever was just selected plays all the way through


def storyboard():
    def intro(app):
        app.launch_fresh()
        time.sleep(3.5)
        app.accept_terms(pause=2.5)

    def c_major(app):
        app.prepare()
        app.play()

    def pause_resume(app):
        app.prepare()
        app.play()
        time.sleep(3)
        app.play_button()  # pause
        time.sleep(2)
        app.play_button()  # resume

    def tempo(app):
        app.prepare()
        slow, brisk = app.slider_point("Tempo", 0.1), app.slider_point("Tempo", 0.6)
        app.play()
        time.sleep(2)
        app.tap(slow, 0.2)
        time.sleep(5)
        app.tap(brisk, 0.2)
        app.tempo_changed = True

    def play_once(app):
        app.prepare()
        app.toggle_loop()
        app.play()

    def pick(**state):
        def action(app):
            app.prepare(**state)
            app.play()
        return action

    def octave(app):
        app.prepare(instrument=None)
        app.tab("Sound")
        up = app.slider_point("Octave", 4 / 6)  # +1
        app.play()
        time.sleep(PHRASE)
        app.tap(up, 0.2)
        app.octave_changed = True

    def accent(app):
        app.prepare(feel="Dotted (3:1)")
        app.tab("Feel")
        more, softer = app.slider_point("Off-beat accent", 0.8), app.slider_point("Down-beat level", 0.35)
        app.play()
        time.sleep(PHRASE)
        app.tap(more, 0.2)
        time.sleep(PHRASE)
        app.tap(softer, 0.2)

    def notation(app):
        app.prepare(key="Eb")
        app.tab("Notation")
        controls = app.layout()
        sharps, flats, one = (app.find(label, nodes=controls) for label in ("Sharps", "Flats", "1"))
        app.play()
        time.sleep(1.5)
        app.tap(sharps, 3)
        app.tap(flats, 3)
        app.tap(one, 0.2)
        app.one_line = True

    def dark(app):
        app.prepare()
        app.theme("Dark")
        app.play()

    def about(app):
        app.stop()
        app.open_about()

    return [
        Scene(10, 14, 1, 0, "A developer preview", "Free and offline: no accounts, no ads, no tracking", intro, False),
        Scene(1, 1, 4, 3, "Jazz Scales Practice ∀", "See it and hear it", c_major),
        Scene(11, 5, 4, 1, "Pause and resume", "Your place is kept", pause_resume),
        Scene(7, 6, 4, 1, "Tempo from 40 to 240 BPM", "Change it while it plays", tempo),
        Scene(12, 4, 6, 0, "Loop", "Switch it off to play the phrase once", play_once),
        Scene(8, 5, 4, 1, "Any of 14 keys", "The chord symbol follows along", pick(key="Eb")),
        Scene(6, 7, 4, 1, "26 scales, grouped by family", "Dorian", pick(scale="Dorian")),
        Scene(17, 9, 4, 1, "Altered", "From the melodic minor modes", pick(scale="Altered")),
        Scene(19, 10, 4, 1, "Blues and more", "Minor blues", pick(scale="Blues (minor)")),
        Scene(2, 2, 4, 2, "Interval patterns", "The same scale in thirds", pick(pattern=2)),
        Scene(18, 4, 4, 1, "Sevenths", "Seven patterns, from steps to sevenths", pick(pattern=6)),
        Scene(20, 9, 4, 1, "Two grand pianos", "Acoustic Grand Piano", pick(instrument="Acoustic Grand Piano")),
        Scene(3, 7, 4, 2, "17 instruments built in", "Vibraphone. A progress bar shows while a sound loads",
              pick(instrument="Vibraphone")),
        Scene(9, 5, 4, 1, "Octave", "Changes what you hear, not what is written", octave),
        Scene(22, 9, 4, 1, "Jazz Guitar", "", pick(instrument="Jazz Guitar")),
        Scene(16, 9, 4, 1, "Upright Bass", "Each sound starts in a suitable octave", pick(instrument="Upright Bass")),
        Scene(23, 10, 4, 1, "Muted Trumpet", "", pick(instrument="Muted Trumpet")),
        Scene(21, 10, 4, 1, "Tenor Sax", "", pick(instrument="Tenor Sax")),
        Scene(5, 7, 5, 2, "Swing feels", "Triplet swing, 2:1", pick(feel="Triplet (2:1)")),
        Scene(13, 11, 3, 1, "Off-beat accent and down-beat level", "Shape a backbeat", accent),
        Scene(14, 14, 4, 0, "Sharps or flats, one line or two", "Spelling changes, sound does not", notation),
        Scene(4, 4, 3, 1, "Light or dark", "Or follow your phone", dark),
        Scene(15, 8, 7, 0, "Free for everyone", "Source and releases on GitHub", about, False),
    ]


def plan(duration):
    """The scenes that fit in `duration` seconds, in storyboard order."""
    scenes = storyboard()
    chosen, total = set(), 0.0
    for s in sorted(scenes, key=lambda s: s.priority):
        if total + s.setup + s.least <= duration or not chosen:
            chosen.add(s)
            total += s.setup + s.least
    return [s for s in scenes if s in chosen]


# --- The app's menus ------------------------------------------------------------------------------

@functools.lru_cache(maxsize=None)
def menu_orders():
    """The items of each dropdown, in the order the app lists them."""
    src = ROOT / "app/src/main"
    kotlin = {f.name: f.read_text() for f in (src / "java/org/gkt/jazzscales").glob("*.kt")}
    data = json.loads((src / "assets/scales.json").read_text())
    families = kotlin["ScaleGroups.kt"].split("SCALE_FAMILIES", 1)[1].split("fun groupScales")[0]
    grouped = [t for t in re.findall(r'"([^"]+)"', families) if t != "Other scales"]
    scales = grouped + ["Other scales"] + [s["name"] for s in data["scales"] if s["name"] not in grouped]
    instruments = re.findall(r'Instrument\((?:Instrument\.PIANO_ID|"\w+"), "([^"]+)"', kotlin["Instruments.kt"])
    feels = [label for text in kotlin.values() for label in re.findall(r'Feel\("[^"]+", "([^"]+)"', text)]
    return [data["keys"], scales, instruments, feels, ["System", "Light", "Dark"]]


# --- Driving the app ------------------------------------------------------------------------------

class App:
    """Taps the app through adb, finding controls by their on-screen text."""

    def __init__(self, adb, serial):
        self.adb_cmd = [adb, "-s", serial]
        size = re.findall(r"(\d+)x(\d+)", self.shell("wm", "size"))[-1]
        self.width, self.height = int(size[0]), int(size[1])
        self.density = int(re.findall(r"\d+", self.shell("wm", "density"))[-1]) / 160
        self.reset_state()

    def reset_state(self):
        """What a freshly installed app shows."""
        self.key, self.scale, self.pattern = "C", "Major (Ionian)", 0
        self.instrument, self.feel, self.current_tab = "Grand Piano (Splendid)", "Straight (1:1)", "Sound"
        self.dark, self.playing, self.about_open = False, False, False
        self.tempo_changed, self.octave_changed, self.loop_off, self.one_line = False, False, False, False
        self.fixed, self.layouts = {}, {}

    def shell(self, *args):
        return subprocess.run([*self.adb_cmd, "shell", *args], capture_output=True, text=True, timeout=60).stdout

    def nodes(self):
        for _ in range(5):
            self.shell("rm", "-f", "/sdcard/ui.xml")
            self.shell("uiautomator", "dump", "/sdcard/ui.xml")
            xml = self.shell("cat", "/sdcard/ui.xml")
            if "<node" in xml:
                found = []
                for n in ET.fromstring(xml).iter("node"):
                    a = n.attrib
                    box = tuple(map(int, re.findall(r"\d+", a["bounds"])))
                    found.append((a["text"], a["class"].rsplit(".", 1)[-1], a["clickable"] == "true", box))
                return found
            time.sleep(0.5)
        raise RuntimeError("could not read the screen")

    @staticmethod
    def centre(box):
        return (box[0] + box[2]) // 2, (box[1] + box[3]) // 2

    def tap(self, point, pause=0.8):
        self.shell("input", "tap", str(point[0]), str(point[1]))
        time.sleep(pause)

    def swipe(self, x, y1, y2, ms=600):
        self.shell("input", "swipe", str(x), str(y1), str(x), str(y2), str(ms))
        time.sleep(0.8)

    def find(self, text, exact=True, nodes=None):
        for t, _, _, box in nodes or self.nodes():
            if (t == text) if exact else (text in t):
                return self.centre(box)
        return None

    def layout(self):
        """The screen's controls, read once per arrangement (the staff's height moves what is below it)."""
        arrangement = (self.key, self.scale, self.pattern, self.current_tab)
        if arrangement not in self.layouts:
            self.layouts[arrangement] = self.nodes()
        return self.layouts[arrangement]

    def field(self, which):
        """The Key, Scale or lower (Instrument / Feel) dropdown."""
        if which != "lower" and which in self.fixed:  # above the staff, so these never move
            return self.fixed[which]
        boxes = sorted((box for _, cls, _, box in self.layout() if cls == "EditText"), key=lambda b: (b[1], b[0]))
        point = self.centre(boxes[{"key": 0, "scale": 1, "lower": -1}[which]])
        if which != "lower":
            self.fixed[which] = point
        return point

    def pixel(self, x, y):
        raw = subprocess.run([*self.adb_cmd, "exec-out", "screencap"], capture_output=True, timeout=60).stdout
        header = len(raw) - self.width * self.height * 4
        start = header + 4 * (y * self.width + x)
        return raw[start:start + 3]

    def tap_text(self, text, exact=True, pause=0.8):
        point = self.find(text, exact)
        if not point:
            raise RuntimeError(f"not on screen: {text!r}")
        self.tap(point, pause)

    def tap_fixed(self, text, pause=0.8):
        """For controls that never move (the top bar): look them up once."""
        if text not in self.fixed:
            self.fixed[text] = self.find(text, nodes=self.layout())
        self.tap(self.fixed[text], pause)

    def choose(self, item):
        """Tap an item in the open menu, scrolling it if needed. A menu reopens where it was left, so the
        app's own item order (see menu_orders) says which way to go."""
        order = next((o for o in menu_orders() if item in o), [])
        x, low, high = self.width // 2, int(self.height * 0.65), int(self.height * 0.35)
        for _ in range(16):
            nodes = self.nodes()
            point = self.find(item, nodes=nodes)
            if point:
                time.sleep(0.3)
                self.tap(point)
                return
            shown = [(order.index(t), box) for t, _, _, box in nodes if t in order]
            up = bool(shown) and order.index(item) < min(i for i, _ in shown)
            if shown:
                x = self.centre(shown[0][1])[0]  # keep the swipe inside the menu
            self.swipe(x, high if up else low, low if up else high)
        raise RuntimeError(f"not in the menu: {item!r}")

    # --- app actions ---

    def launch_fresh(self):
        self.shell("pm", "clear", PKG)
        self.reset_state()
        self.shell("am", "start", "-n", f"{PKG}/.MainActivity")

    def accept_terms(self, pause=0.8):
        for _ in range(10):
            if self.find("Continue"):
                break
            time.sleep(0.5)
        self.tap_text("I understand", exact=False, pause=pause)
        self.tap_text("Continue")
        time.sleep(1.5)

    def find_play_button(self):
        buttons = [box for _, _, clickable, box in self.layout() if clickable and box[1] > self.height * 0.8]
        self.fixed["fab_box"] = max(buttons, key=lambda b: b[2])
        self.fixed["fab"] = self.centre(self.fixed["fab_box"])

    def play_button(self):
        """The floating Play/Pause/Resume button has no text in the accessibility tree: find it by place."""
        if "fab" not in self.fixed:
            self.find_play_button()
        self.tap(self.fixed["fab"], 0.2)

    def play(self):
        if not self.playing:
            self.play_button()
            self.playing = True
        self.played_at = time.time()

    def stop(self):
        """Stop sits to the left of Pause. It is tapped by place because reading the screen is very slow
        while notes are playing (the moving highlight never lets the screen settle)."""
        if self.playing:
            right, y = self.fixed["fab_box"][2], self.fixed["fab"][1]
            self.tap((right - int(123 * self.density), y), 0.4)
            self.playing = False

    def tab(self, name):
        if self.current_tab != name:
            self.tap(self.find(name, nodes=self.layout()))
            self.current_tab = name

    def slider_point(self, label, fraction):
        """Where to tap to set a slider. Call it before pressing Play (see stop)."""
        nodes = self.layout()
        y = self.find(label, nodes=nodes)[1]
        bars = [box for _, cls, _, box in nodes if cls == "SeekBar"]
        box = min(bars, key=lambda b: abs(self.centre(b)[1] - y))
        inset = int(18 * self.density)
        x = box[0] + inset + int(fraction * (box[2] - box[0] - 2 * inset))
        return x, self.centre(box)[1]

    def slider(self, label, fraction):
        self.tap(self.slider_point(label, fraction), 0.2)

    def toggle_loop(self):
        x, y = self.find("Loop", nodes=self.layout())
        self.tap((x, y + int(54 * self.density)), 0.5)  # the switch is just under its label
        self.loop_off = not self.loop_off

    def theme(self, name):
        self.tap_fixed("Theme")
        self.choose(name)
        self.dark = name == "Dark"

    def open_about(self):
        self.tap_fixed("About", pause=3)
        for _ in range(3):
            self.swipe(self.width // 2, int(self.height * 0.7), int(self.height * 0.3), 500)
        self.about_open = True

    def select(self, which, wanted):
        """Open a dropdown (see field) and pick `wanted`."""
        self.tap(self.field(which))
        self.choose(wanted)

    def select_instrument(self, name):
        """Pick a sound and wait for it to load. While loading, the button reads "Loading…" and is wider,
        so wait for the spot just left of the Play button to return to the background colour."""
        if "fab_box" not in self.fixed:
            self.find_play_button()
        spot = self.fixed["fab_box"][0] - int(15 * self.density), self.fixed["fab"][1]
        background = self.pixel(*spot)
        self.select("lower", name)
        for _ in range(60):
            if self.pixel(*spot) == background:
                return
            time.sleep(0.3)
        raise RuntimeError("the instrument never finished loading")

    def prepare(self, key="C", scale="Major (Ionian)", pattern=0, instrument=None, feel="Straight (1:1)"):
        """Stop, then put the app in a known state, changing only what differs."""
        self.stop()
        if self.about_open:
            self.tap_text("Close")
            self.about_open = False
        if self.one_line:
            self.tap_text("2")
            self.one_line = False
        if self.tempo_changed:
            self.slider("Tempo", 0.28)  # back to about the default
            self.tempo_changed = False
        if self.loop_off:
            self.toggle_loop()
        if self.octave_changed:
            self.tab("Sound")
            self.slider("Octave", 0.5)
            self.octave_changed = False
        if key != self.key:
            self.select("key", key)
            self.key = key
        if scale != self.scale:
            self.select("scale", scale)
            self.scale = scale
        if pattern != self.pattern:
            self.slider("Intervals", pattern / 6)
            self.pattern = pattern
            time.sleep(0.6)
        if instrument and instrument != self.instrument:
            self.tab("Sound")
            self.select_instrument(instrument)
            self.instrument = instrument
        if feel != self.feel:
            self.tab("Feel")
            self.select("lower", feel)
            self.feel = feel


# --- Tools ------------------------------------------------------------------------------------------

def sdk_dir():
    candidates = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    local = ROOT / "local.properties"
    if local.exists():
        candidates += re.findall(r"^sdk\.dir=(.*)$", local.read_text(), re.M)
    candidates += ["/opt/homebrew/share/android-commandlinetools", str(Path.home() / "Library/Android/sdk"),
                   str(Path.home() / "Android/Sdk")]
    return next((Path(c) for c in candidates if c and Path(c).is_dir()), None)


def need(name, sdk_sub=None):
    sdk = sdk_dir()
    if sdk_sub and sdk and (sdk / sdk_sub / name).exists():
        return str(sdk / sdk_sub / name)
    found = shutil.which(name)
    if not found:
        sys.exit(f"{name} is not installed (see the notes at the top of {Path(__file__).name})")
    return found


def build_apk():
    env = dict(os.environ)
    brew_jdk = Path("/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home")
    if "JAVA_HOME" not in env and brew_jdk.is_dir():
        env["JAVA_HOME"] = str(brew_jdk)
    if sdk_dir():
        env.setdefault("ANDROID_HOME", str(sdk_dir()))
    print("==> Building the app", flush=True)
    subprocess.run([str(ROOT / "gradlew"), "-q", "assembleDebug"], cwd=ROOT, env=env, check=True)
    return ROOT / "app/build/outputs/apk/debug/app-debug.apk"


def running_emulator(adb):
    out = subprocess.run([adb, "devices"], capture_output=True, text=True).stdout
    return next(iter(re.findall(r"^(emulator-\d+)\tdevice$", out, re.M)), None)


def start_emulator(adb, avd, log):
    print(f"==> Starting a hidden emulator ({avd})", flush=True)
    subprocess.Popen([need("emulator", "emulator"), "-avd", avd, "-no-window", "-no-boot-anim"],
                     stdout=open(log, "w"), stderr=subprocess.STDOUT, start_new_session=True)
    for _ in range(150):
        serial = running_emulator(adb)
        if serial and subprocess.run([adb, "-s", serial, "shell", "getprop", "sys.boot_completed"],
                                     capture_output=True, text=True).stdout.strip() == "1":
            time.sleep(5)
            return serial
        time.sleep(2)
    sys.exit(f"the emulator did not start; see {log}. Create the AVD with tools/run-emulator.sh")


def polish_screen(app, on):
    """A tidy status bar and visible touches while recording; undone afterwards."""
    def demo(*args):
        app.shell("am", "broadcast", "-a", "com.android.systemui.demo", *args)

    app.shell("settings", "put", "system", "show_touches", "1" if on else "0")
    app.shell("settings", "put", "global", "sysui_demo_allowed", "1" if on else "0")
    app.shell("svc", "power", "stayon", "true" if on else "false")
    if not on:
        demo("-e", "command", "exit")
        return
    demo("-e", "command", "enter")
    demo("-e", "command", "clock", "-e", "hhmm", "1000")
    demo("-e", "command", "notifications", "-e", "visible", "false")
    demo("-e", "command", "battery", "-e", "level", "100", "-e", "plugged", "false")
    demo("-e", "command", "network", "-e", "wifi", "show", "-e", "level", "4", "-e", "mobile", "hide")


# --- Record, caption, check -------------------------------------------------------------------------

def record(app, adb, serial, scenes, duration, work):
    raw = work / "raw.mkv"
    raw.unlink(missing_ok=True)
    has_intro = not scenes[0].audible and scenes[0].title == "A developer preview"
    app.launch_fresh()
    app.shell("cmd", "uimode", "night", "no")
    if has_intro:
        app.shell("am", "force-stop", PKG)
    else:
        app.accept_terms()
        time.sleep(1)
        app.find_play_button()

    recorder = subprocess.Popen(
        [need("scrcpy"), "-s", serial, "--no-playback", "--no-window", "--require-audio",
         "--audio-source=playback", "--audio-codec=flac", "--max-fps=30", "--video-bit-rate=12M",
         f"--time-limit={int(duration * 2) + 180}", f"--record={raw}"],
        stdout=open(work / "scrcpy.log", "w"), stderr=subprocess.STDOUT, env={**os.environ, "ADB": adb})
    launched = time.time()
    log = []
    try:
        time.sleep(5)  # scrcpy buffers its output, so just give it time to start
        if recorder.poll() is not None:
            sys.exit(f"the recorder stopped at once:\n{(work / 'scrcpy.log').read_text()}")
        began = None
        for i, scene in enumerate(scenes):
            rest = scenes[i + 1:]
            started = time.time()
            if has_intro and i == 0:
                app.shell("am", "start", "-n", f"{PKG}/.MainActivity")
                time.sleep(1)
                started = time.time()
                began = started
                scene_action = lambda a: (time.sleep(3), a.accept_terms(pause=2.5))
            else:
                began = began or started
                scene_action = scene.action
            app.played_at = None
            scene_action(app)
            # Share the time that is left between this scene and the ones after it.
            left = duration - (time.time() - began) - scene.least - sum(s.setup + s.least for s in rest)
            weights = scene.weight + sum(s.weight for s in rest)
            extra = max(0.0, left) * (scene.weight / weights if weights else 1.0)
            time.sleep(scene.least + extra)
            log.append({"title": scene.title, "subtitle": scene.subtitle, "start": started - launched,
                        "heard_from": app.played_at - launched if scene.audible and app.played_at else None,
                        "end": time.time() - launched})
            print(f"    {time.time() - began:6.1f}s  {scene.title}", flush=True)
        stopped = time.time() - launched
    finally:
        recorder.send_signal(signal.SIGINT)
        recorder.wait(timeout=60)
    return raw, log, stopped


def probe(path, entries, stream=None):
    cmd = ["ffprobe", "-v", "error"] + (["-select_streams", stream] if stream else [])
    return subprocess.check_output(cmd + ["-show_entries", entries, "-of", "csv=p=0", str(path)], text=True).strip()


def compose(raw, log, stopped, output, font, work):
    """Frames the recording for a portrait 1080x1920 video with a caption above it."""
    raw_length = float(probe(raw, "format=duration"))
    lead = max(0.0, stopped - raw_length)  # time between launching the recorder and its first frame
    start = log[0]["start"] - lead
    start = max(0.0, start)
    length = raw_length - start
    magick = shutil.which("magick") or need("convert")

    inputs = ["-ss", f"{start:.2f}", "-i", str(raw)]
    chain = ["[0:v]fps=30,scale=-2:1650,setsar=1,tpad=stop_mode=clone:stop_duration=60[phone]",
             f"color=c=0x16181d:s=1080x1920:r=30:d={length:.2f}[bg]",
             "[bg][phone]overlay=(W-w)/2:248:shortest=1[v0]"]
    windows = []
    for i, scene in enumerate(log):
        a = max(0.0, scene["start"] - lead - start)
        b = (log[i + 1]["start"] - lead - start) if i + 1 < len(log) else length
        windows.append((a, b))
        png = work / f"caption{i:02d}.png"
        args = [magick, "-size", "1080x240", "xc:#16181d", "-font", font, "-gravity", "north",
                "-fill", "#f2b53e", "-pointsize", "58", "-annotate", "+0+58", scene["title"]]
        if scene["subtitle"]:
            args += ["-fill", "#e4e6ea", "-pointsize", "32", "-annotate", "+0+150", scene["subtitle"]]
        subprocess.run(args + [str(png)], check=True)
        inputs += ["-i", str(png)]
        chain.append(f"[v{i}][{i + 1}:v]overlay=0:0:enable='gte(t,{a:.2f})*lt(t,{b:.2f})'[v{i + 1}]")
    chain.append(f"[v{len(log)}]fade=t=out:st={length - 1:.2f}:d=1,format=yuv420p[v]")
    chain.append(f"[0:a]afade=t=out:st={length - 1.2:.2f}:d=1.2[a]")

    output.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-v", "error", "-y", *inputs, "-filter_complex", ";".join(chain),
                    "-map", "[v]", "-map", "[a]", "-c:v", "libx264", "-preset", "medium", "-crf", "21",
                    "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", "-t", f"{length:.2f}", str(output)],
                   check=True)

    silent = []
    for scene, (a, b) in zip(log, windows):
        if scene["heard_from"] is None:
            continue
        heard = max(a, scene["heard_from"] - lead - start)
        result = subprocess.run(["ffmpeg", "-hide_banner", "-ss", f"{heard:.2f}", "-t", f"{max(1.0, b - heard):.2f}",
                                 "-i", str(output), "-vn", "-af", "volumedetect", "-f", "null", "-"],
                                capture_output=True, text=True).stderr
        peak = re.search(r"max_volume: (-?[\d.]+) dB", result)
        if not peak or float(peak.group(1)) < -40:
            silent.append(scene["title"])
    return length, silent


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--duration", type=float, default=30, help="length in seconds, 15 to 600 (default 30)")
    parser.add_argument("--output", type=Path, default=ROOT / "build/demo/jazz-scales-demo.mp4")
    parser.add_argument("--apk", type=Path, help="app to record (default: build the current source)")
    parser.add_argument("--avd", default="pixel8", help="AVD to start if no emulator is running")
    parser.add_argument("--font", help="TrueType font for the captions")
    parser.add_argument("--list", action="store_true", help="print the scenes for this duration and exit")
    args = parser.parse_args()
    if not 15 <= args.duration <= 600:
        parser.error("--duration must be between 15 and 600 seconds")

    scenes = plan(args.duration)
    if args.list:
        for s in scenes:
            print(f"{s.title}  ({s.subtitle})" if s.subtitle else s.title)
        print(f"{len(scenes)} scenes in about {args.duration:.0f} s")
        return

    font = args.font or next((f for f in FONTS if Path(f).exists()), None)
    if not font:
        sys.exit("no caption font found; pass --font /path/to/font.ttf")
    for tool in ("scrcpy", "ffmpeg", "ffprobe"):
        need(tool)
    adb = need("adb", "platform-tools")
    output = args.output.expanduser().resolve()
    work = ROOT / "build/demo/work"
    work.mkdir(parents=True, exist_ok=True)
    apk = args.apk.expanduser().resolve() if args.apk else build_apk()

    serial = running_emulator(adb)
    started_here = not serial
    if started_here:
        serial = start_emulator(adb, args.avd, work / "emulator.log")
    app = App(adb, serial)
    try:
        print(f"==> Installing {apk.name} on {serial}", flush=True)
        subprocess.run([adb, "-s", serial, "uninstall", PKG], capture_output=True)
        subprocess.run([adb, "-s", serial, "install", str(apk)], check=True, capture_output=True)
        polish_screen(app, True)
        print(f"==> Recording {len(scenes)} scenes, about {args.duration:.0f} s", flush=True)
        raw, log, stopped = record(app, adb, serial, scenes, args.duration, work)
        (work / "scenes.json").write_text(json.dumps(log, indent=1))
    finally:
        polish_screen(app, False)
        app.shell("am", "force-stop", PKG)
        if started_here:
            subprocess.run([adb, "-s", serial, "emu", "kill"], capture_output=True)

    print("==> Adding captions", flush=True)
    length, silent = compose(raw, log, stopped, output, font, work)
    print(f"==> {output}  ({int(length // 60)}:{int(length % 60):02d})")
    if silent:
        sys.exit(f"FAILED: no sound in: {', '.join(silent)}")
    print("    every playing scene has sound")


if __name__ == "__main__":
    main()
