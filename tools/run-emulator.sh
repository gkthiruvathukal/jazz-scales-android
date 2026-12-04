#!/usr/bin/env bash
# Build the debug app, start an emulator (creating the AVD if needed), install and launch.
#
#   tools/run-emulator.sh [--avd NAME] [--headless] [--no-build] [--wipe]
#
# Finds the SDK from ANDROID_HOME, ANDROID_SDK_ROOT, local.properties (sdk.dir) or the usual
# install locations, and JDK 17 from JAVA_HOME or Homebrew/system locations. If an emulator or
# device is already connected it is reused. Set GRADLE_TASK to override (default: installDebug).
set -euo pipefail

AVD="pixel8"
HEADLESS=0
BUILD=1
WIPE=0
API=35
IMAGE="system-images;android-${API};google_apis;$(uname -m | sed 's/x86_64/x86_64/;s/arm64/arm64-v8a/;s/aarch64/arm64-v8a/')"
PKG="org.gkt.jazzscales"

while [ $# -gt 0 ]; do
  case "$1" in
    --avd) AVD="$2"; shift ;;
    --headless) HEADLESS=1 ;;
    --no-build) BUILD=0 ;;
    --wipe) WIPE=1 ;;
    -h|--help) sed -n '2,9p' "$0"; exit 0 ;;
    *) echo "Unknown option: $1" >&2; exit 2 ;;
  esac
  shift
done

cd "$(dirname "$0")/.."

die() { echo "error: $*" >&2; exit 1; }

# --- JDK 17 -----------------------------------------------------------------
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
  for c in /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
           /usr/local/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
           /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-17-openjdk; do
    [ -x "$c/bin/java" ] && JAVA_HOME="$c" && break
  done
  if [ -z "${JAVA_HOME:-}" ] && command -v /usr/libexec/java_home >/dev/null 2>&1; then
    JAVA_HOME="$(/usr/libexec/java_home -v 17 2>/dev/null || true)"
  fi
fi
[ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] || die "JDK 17 not found; set JAVA_HOME."
export JAVA_HOME

# --- Android SDK ------------------------------------------------------------
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [ -z "$SDK" ] && [ -f local.properties ]; then
  SDK="$(sed -n 's/^sdk\.dir=//p' local.properties | head -1)"
fi
if [ -z "$SDK" ]; then
  for c in /opt/homebrew/share/android-commandlinetools "$HOME/Library/Android/sdk" "$HOME/Android/Sdk"; do
    [ -d "$c" ] && SDK="$c" && break
  done
fi
[ -n "$SDK" ] && [ -d "$SDK" ] || die "Android SDK not found; set ANDROID_HOME."
export ANDROID_HOME="$SDK" ANDROID_SDK_ROOT="$SDK"
[ -f local.properties ] || echo "sdk.dir=$SDK" > local.properties

CMDLINE="$SDK/cmdline-tools/latest/bin"
[ -d "$CMDLINE" ] || CMDLINE="$(dirname "$(command -v sdkmanager 2>/dev/null || echo /nonexistent/x)")"
export PATH="$SDK/platform-tools:$SDK/emulator:$CMDLINE:$PATH"
for t in adb emulator avdmanager sdkmanager; do
  command -v "$t" >/dev/null || die "'$t' not found under $SDK (run tools/setup-env.sh)."
done

# --- Build ------------------------------------------------------------------
if [ "$BUILD" = 1 ]; then
  echo "==> Building debug APK"
  ./gradlew assembleDebug
fi
APK="app/build/outputs/apk/debug/app-debug.apk"
[ -f "$APK" ] || die "$APK missing; run without --no-build."

# --- Emulator ---------------------------------------------------------------
adb start-server >/dev/null
if adb devices | awk 'NR>1 && $2=="device"' | grep -q .; then
  echo "==> Using already connected device"
else
  if ! emulator -list-avds | grep -qx "$AVD"; then
    echo "==> Creating AVD '$AVD' ($IMAGE)"
    yes | sdkmanager --licenses >/dev/null 2>&1 || true
    sdkmanager "platform-tools" "emulator" "$IMAGE" >/dev/null
    echo no | avdmanager create avd -n "$AVD" -k "$IMAGE" -d pixel_8 >/dev/null
  fi
  echo "==> Starting emulator '$AVD'"
  ARGS=(-avd "$AVD" -no-snapshot-save)
  [ "$HEADLESS" = 1 ] && ARGS+=(-no-window -no-audio -gpu swiftshader_indirect)
  [ "$WIPE" = 1 ] && ARGS+=(-wipe-data)
  nohup emulator "${ARGS[@]}" >"build/emulator.log" 2>&1 &
  adb wait-for-device
  echo "==> Waiting for boot (first boot can take a few minutes)"
  for _ in $(seq 1 180); do
    [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break
    sleep 2
  done
  [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] || die "emulator did not boot; see build/emulator.log"
fi

# --- Install and launch -----------------------------------------------------
echo "==> Installing"
adb install -r "$APK"
echo "==> Launching"
adb shell am start -n "$PKG/.MainActivity" >/dev/null
echo "Done. Screenshot: adb exec-out screencap -p > shot.png"
