#!/usr/bin/env bash
# Снимает скриншоты ключевых экранов BusSeats в эмуляторе Android (API 37.2).
set -euo pipefail

SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_HOME="$SDK_ROOT"
export ANDROID_SDK_ROOT="$SDK_ROOT"
ADB="$SDK_ROOT/platform-tools/adb"
EMULATOR="$SDK_ROOT/emulator/emulator"
AVD_NAME="busseats_screenshots"
SYSTEM_IMAGE="system-images;android-37.2;google_apis;x86_64"
APK="BusSeatsAndroid/app/build/outputs/apk/debug/app-debug.apk"
PACKAGE="com.example.busseats"
OUT_DIR="screenshots/android"

mkdir -p "$OUT_DIR"
test -f "$APK"

# Создаём AVD с современным профилем телефона (1080×2400).
echo "no" | avdmanager create avd \
  --force \
  --name "$AVD_NAME" \
  --package "$SYSTEM_IMAGE" \
  --device "pixel_7" > /dev/null

# Запускаем эмулятор без окна.
"$EMULATOR" -avd "$AVD_NAME" \
  -no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim \
  -camera-back none -camera-front none -accel on \
  > /tmp/emulator.log 2>&1 &
EMULATOR_PID=$!

cleanup() {
  "$ADB" emu kill > /dev/null 2>&1 || true
  kill "$EMULATOR_PID" > /dev/null 2>&1 || true
}
trap cleanup EXIT

if ! timeout 180 "$ADB" wait-for-device; then
  echo "Эмулятор не появился в adb за 3 минуты"
  tail -n 80 /tmp/emulator.log || true
  exit 1
fi

echo "Ждём загрузку эмулятора..."
BOOTED=0
for _ in $(seq 1 180); do
  if [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then
    BOOTED=1
    break
  fi
  sleep 3
done
if [ "$BOOTED" != "1" ]; then
  echo "Эмулятор не загрузился за 9 минут"
  tail -n 80 /tmp/emulator.log || true
  exit 1
fi
sleep 5

# Снимаем экран блокировки и отключаем анимации, чтобы кадры успевали отрисоваться.
"$ADB" shell wm dismiss-keyguard > /dev/null 2>&1 || true
"$ADB" shell input keyevent 82 > /dev/null 2>&1 || true
"$ADB" shell settings put global window_animation_scale 0
"$ADB" shell settings put global transition_animation_scale 0
"$ADB" shell settings put global animator_duration_scale 0

# Демо-режим строки состояния: время 9:41, полная батарея, Wi-Fi и 5G.
"$ADB" shell settings put global sysui_demo_allowed 1 > /dev/null 2>&1 || true
"$ADB" shell am broadcast -a com.android.systemui.demo -e command enter > /dev/null 2>&1 || true
"$ADB" shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941 > /dev/null 2>&1 || true
"$ADB" shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false > /dev/null 2>&1 || true
"$ADB" shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e mobile show -e datatype 5g -e level 4 > /dev/null 2>&1 || true

"$ADB" install -r "$APK"

capture() {
  local scenario="$1"
  local filename="$2"
  local dark="$3"

  "$ADB" shell am force-stop "$PACKAGE" > /dev/null 2>&1 || true
  # Сценарий и тема передаются через extras; приложение читает их только в debug-сборке.
  "$ADB" shell am start -W -n "$PACKAGE/.MainActivity" \
    --es screenshot_case "$scenario" \
    --ez screenshot_dark "$dark" > /dev/null
  sleep 5

  # Убеждаемся, что приложение не упало при запуске.
  if [ -z "$("$ADB" shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r')" ]; then
    echo "Приложение не запустилось (сценарий $scenario). Лог:"
    "$ADB" logcat -d -t 150 | tail -n 150 || true
    exit 1
  fi

  "$ADB" exec-out screencap -p > "$OUT_DIR/$filename"
  echo "Сохранено: $OUT_DIR/$filename ($(wc -c < "$OUT_DIR/$filename") байт)"
}

capture search       01-search-light.png         false
capture results      02-results-light.png        false
capture notFound     03-not-found-light.png      false
capture seatMap      04-seat-map-light.png       false
capture fullSeatMap  05-seat-map-full-light.png  false
capture emptySeatMap 06-seat-map-empty-light.png false
capture seatMap      07-seat-map-dark.png        true
capture settings     08-settings-light.png       false
capture settings     09-settings-dark.png        true
capture addBus       10-add-bus-light.png        false
capture seatEditor   11-seat-editor-light.png    false
