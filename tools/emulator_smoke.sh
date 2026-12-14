#!/usr/bin/env bash
set -u

APK=$(ls dist/*.apk | head -n 1)
echo "=== Installing $APK ==="
adb install -r "$APK"
INSTALL_RC=$?
echo "adb install exit=$INSTALL_RC"
if [ $INSTALL_RC -ne 0 ]; then
  adb shell getprop ro.product.cpu.abilist
  exit $INSTALL_RC
fi

adb logcat -c
echo "=== Launching OpeningActivity ==="
adb shell am start -W -n com.aitrainer.game/.OpeningActivity
sleep 3
echo "=== Current focus before Skip ==="
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true

# Tap top-right Skip button (dp(94)x dp(48) at topMargin=dp(42), marginEnd=dp(18) on Pixel 6 1080x2400 @ 420dpi -> ~x=900, y=180)
echo "=== Tapping Skip button at 900 180 ==="
adb shell input tap 900 180
sleep 8

echo "=== Current focus after Skip ==="
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true

PID=$(adb shell pidof com.aitrainer.game | tr -d '\r\n')
echo "=== App PID after 8s: '${PID}' ==="

echo "=== App internal error.log ==="
adb exec-out run-as com.aitrainer.game cat files/logs/error.log 2>&1 || true

echo "=== Logcat crashes & errors ==="
adb logcat -d -v time | grep -E '(AndroidRuntime|FATAL EXCEPTION|DEBUG|libGDX|GLThread|aitrainer|System\.err|UnsatisfiedLink|GdxRuntime|SoundPool|FreeType|MediaPlayer|VideoView|libc|art|OpenGL|EGL)' | tail -n 250

if [ -z "$PID" ]; then
  echo "FAIL: com.aitrainer.game is not running after Skip!"
  exit 1
fi
echo "PASS: com.aitrainer.game is running (PID=$PID)"
