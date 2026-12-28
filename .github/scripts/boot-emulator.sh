#!/usr/bin/env bash
# Boots a headless emulator for the Android API level in $1, with system image flavour $2.
# Only the licences already accepted on the build machine are used: standard input is closed,
# so a prompt for a new one gets no answer and the job fails.
set -euo pipefail
api="$1"
image="system-images;android-${api};${2:-google_apis};x86_64"
tools="$ANDROID_HOME/cmdline-tools/latest/bin"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
# avdmanager and the emulator must agree on where virtual devices live.
export ANDROID_AVD_HOME="$HOME/.android/avd"
mkdir -p "$ANDROID_AVD_HOME"

"$tools/sdkmanager" --install "$image" platform-tools emulator < /dev/null > /dev/null
# A phone-sized screen. The default is 320 by 640 pixels.
"$tools/avdmanager" create avd --force --name test --package "$image" --device pixel_5 < /dev/null
nohup "$ANDROID_HOME/emulator/emulator" -avd test -no-window -no-audio -no-boot-anim -no-snapshot \
  -gpu swiftshader_indirect -memory 3072 > emulator.log 2>&1 &

trap 'echo "--- emulator log"; tail -50 emulator.log' ERR
sleep 15
pgrep -f qemu-system > /dev/null || { echo "The emulator stopped at once"; false; }
timeout 600 adb wait-for-device
timeout 600 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 5; done'
sleep 20
for scale in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$scale" 0
done
adb shell input keyevent 82
echo "$ANDROID_HOME/platform-tools" >> "$GITHUB_PATH"
