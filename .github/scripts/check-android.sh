#!/usr/bin/env bash
set -euo pipefail

mkdir -p app/build/screenshots
collect_screenshots() {
  local result=$?
  for name in scanner add date; do
    adb pull "/sdcard/matlager-$name.png" "app/build/screenshots/matlager-$name.png" || true
  done
  if [ "$result" -ne 0 ]; then
    adb shell screencap -p /sdcard/matlager-failure.png || true
    adb pull /sdcard/matlager-failure.png app/build/screenshots/matlager-failure.png || true
  fi
}
trap collect_screenshots EXIT

# The emulator can go to sleep while Gradle builds the instrumentation APK.
# Keep it awake so both Compose and native calendar dialogs receive window focus.
adb shell settings put global stay_on_while_plugged_in 7
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
bash ./gradlew --no-daemon connectedDebugAndroidTest

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n no.berlar.matlager.app.test191/no.berlar.matlager.MainActivity
adb shell sleep 5
adb shell screencap -p /sdcard/matlager-home.png
adb pull /sdcard/matlager-home.png app/build/screenshots/matlager-home.png
adb shell uiautomator dump /sdcard/matlager-home.xml
adb pull /sdcard/matlager-home.xml app/build/screenshots/matlager-home.xml
grep -q 'Matlager' app/build/screenshots/matlager-home.xml

for name in scanner add date; do
  adb shell test -s "/sdcard/matlager-$name.png"
done

# Keep the full offline report before the live test replaces Gradle's output.
cp -r app/build/outputs/androidTest-results app/build/screenshots/offline-tests

# Exercise the packaged WebView bridge and Room on three isolated Android stores.
bash ./gradlew --no-daemon connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=no.berlar.matlager.PeerInternetTest,no.berlar.matlager.BackgroundInternetTest \
  -Pandroid.testInstrumentationRunnerArguments.matlagerLivePeer=true

cp -r app/build/outputs/androidTest-results app/build/screenshots/internet-tests
# Disable both uplinks on this disposable emulator and exercise encrypted sockets
# without a broker, DNS, account or even an active default network.
adb shell svc data disable
adb shell svc wifi disable
sleep 4
bash ./gradlew --offline --no-daemon connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=no.berlar.matlager.LocalSyncTest#noInternetPairingImagesEditsReconnectAndRemoval \
  -Pandroid.testInstrumentationRunnerArguments.offlineSockets=true
