#!/usr/bin/env bash
# Install what is needed to build and run the app: JDK 17, the Android SDK command-line tools,
# and the SDK packages (platform 35, build-tools 35.0.0, platform-tools, emulator, system image).
# Supports macOS (Homebrew) and Debian/Ubuntu-style Linux (apt). Safe to re-run.
#
#   tools/setup-env.sh
#
# Afterwards run tools/run-emulator.sh. Use the exports it prints in your shell profile if you
# also want to run ./gradlew or adb yourself.
set -euo pipefail

cd "$(dirname "$0")/.."
die() { echo "error: $*" >&2; exit 1; }
OS="$(uname -s)"
ARCH="$(uname -m)"
case "$ARCH" in arm64|aarch64) ABI=arm64-v8a ;; *) ABI=x86_64 ;; esac
IMAGE="system-images;android-35;google_apis;$ABI"
CMDLINE_ZIP_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

case "$OS" in
  Darwin)
    command -v brew >/dev/null || die "Homebrew is required: https://brew.sh"
    brew list --formula openjdk@17 >/dev/null 2>&1 || brew install openjdk@17
    brew list --cask android-commandlinetools >/dev/null 2>&1 || brew install --cask android-commandlinetools
    JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
    SDK="${ANDROID_HOME:-$(brew --prefix)/share/android-commandlinetools}"
    SDKMANAGER="$(command -v sdkmanager || echo "$SDK/cmdline-tools/latest/bin/sdkmanager")"
    ;;
  Linux)
    command -v apt-get >/dev/null || die "Only apt-based Linux is automated. Install JDK 17 and the Android command-line tools by hand (see README), then run tools/run-emulator.sh."
    SUDO=""; [ "$(id -u)" = 0 ] || SUDO="sudo"
    $SUDO apt-get update
    $SUDO apt-get install -y openjdk-17-jdk unzip curl
    JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
    SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
    SDKMANAGER="$SDK/cmdline-tools/latest/bin/sdkmanager"
    if [ ! -x "$SDKMANAGER" ]; then
      [ "$ARCH" = x86_64 ] || echo "note: Google's Linux command-line tools are x86_64; they may not run on $ARCH." >&2
      tmp="$(mktemp -d)"; trap 'rm -rf "$tmp"' EXIT
      curl -fL "$CMDLINE_ZIP_URL" -o "$tmp/cmdline-tools.zip"
      unzip -q "$tmp/cmdline-tools.zip" -d "$tmp"
      mkdir -p "$SDK/cmdline-tools"
      rm -rf "$SDK/cmdline-tools/latest"
      mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
    fi
    if [ ! -e /dev/kvm ]; then
      echo "note: /dev/kvm not found; the emulator will be very slow or won't start without hardware virtualization." >&2
    fi
    ;;
  *) die "Unsupported OS: $OS (on Windows use WSL2 with Ubuntu, or Android Studio)." ;;
esac

[ -x "$SDKMANAGER" ] || die "sdkmanager not found at $SDKMANAGER"
export JAVA_HOME
mkdir -p "$SDK"

echo "==> Accepting licenses and installing SDK packages into $SDK"
yes | "$SDKMANAGER" --sdk_root="$SDK" --licenses >/dev/null 2>&1 || true
"$SDKMANAGER" --sdk_root="$SDK" "platform-tools" "platforms;android-35" "build-tools;35.0.0" "emulator" "$IMAGE"

echo "sdk.dir=$SDK" > local.properties

cat <<EOF

Done. Optional shell profile lines (tools/run-emulator.sh does not need them):

  export JAVA_HOME="$JAVA_HOME"
  export ANDROID_HOME="$SDK"
  export PATH="\$ANDROID_HOME/platform-tools:\$ANDROID_HOME/emulator:\$PATH"

Next: tools/run-emulator.sh
EOF
