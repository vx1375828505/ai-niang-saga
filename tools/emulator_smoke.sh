#!/usr/bin/env bash
set -euo pipefail

APK=$(find dist -maxdepth 1 -name '*.apk' | head -n 1)
if [ -z "$APK" ]; then
  echo "FAIL: No APK found in dist/"
  exit 1
fi

echo "=== Installing $APK ==="
adb install -r "$APK"

dismiss_anr() {
  local focus
  focus=$(adb shell dumpsys window | grep -E 'mCurrentFocus' | tail -n 1 || true)
  if echo "$focus" | grep -q "Application Not Responding"; then
    echo "=== Dismissing system ANR dialog: $focus ==="
    adb shell uiautomator dump /sdcard/anr.xml >/dev/null 2>&1 || true
    local coords
    coords=$(adb shell cat /sdcard/anr.xml 2>/dev/null | python3 -c '
import sys, re, xml.etree.ElementTree as ET
data = sys.stdin.read()
try:
    root = ET.fromstring(data)
    for node in root.iter("node"):
        rid = node.attrib.get("resource-id", "")
        txt = node.attrib.get("text", "")
        if "aerr_close" in rid or "aerr_wait" in rid or txt in ("Close app", "Wait"):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                print((x1+x2)//2, (y1+y2)//2)
                sys.exit(0)
except Exception:
    pass
' || true)
    if [ -n "$coords" ]; then
      echo "Tapping ANR button at $coords"
      adb shell input tap $coords
    else
      adb shell input keyevent 4 || true
    fi
    sleep 2
  fi
}

adb logcat -c
dismiss_anr

echo "=== Launching OpeningActivity ==="
adb shell am start -W -n com.aitrainer.game/.OpeningActivity
sleep 3
dismiss_anr

echo "=== Window focus before Skip ==="
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true

# Find Skip button via uiautomator, fallback to top-right coordinates for 1080x2400
SKIP_COORDS=""
if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; then
  SKIP_COORDS=$(adb shell cat /sdcard/ui.xml 2>/dev/null | python3 -c '
import sys, re, xml.etree.ElementTree as ET
data = sys.stdin.read()
try:
    root = ET.fromstring(data)
    for node in root.iter("node"):
        txt = node.attrib.get("text", "")
        if "Skip" in txt or "跳过" in txt or "跳過" in txt:
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
            if m:
                x1, y1, x2, y2 = map(int, m.groups())
                print((x1+x2)//2, (y1+y2)//2)
                sys.exit(0)
except Exception:
    pass
' || true)
fi

if [ -n "$SKIP_COORDS" ]; then
  echo "=== Tapping Skip button at $SKIP_COORDS (from uiautomator) ==="
  adb shell input tap $SKIP_COORDS
else
  echo "=== Tapping Skip button at fallback 910 175 ==="
  adb shell input tap 910 175
fi

echo "=== Waiting 12s for AndroidLauncher to initialize and render ==="
for i in 1 2 3 4; do
  sleep 3
  dismiss_anr
  CUR_FOCUS=$(adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true)
  echo "--- t=$((i*3))s focus ---"
  echo "$CUR_FOCUS"
  if echo "$CUR_FOCUS" | grep -q "AndroidLauncher"; then
    echo "Reached AndroidLauncher!"
  fi
done

PID=$(adb shell pidof com.aitrainer.game || true)
echo "=== App PID after wait: '$PID' ==="

echo "=== App internal error.log ==="
ERROR_LOG=$(adb shell run-as com.aitrainer.game cat files/logs/error.log 2>&1 || true)
echo "$ERROR_LOG"

echo "=== Logcat (AndroidRuntime / FATAL / DEBUG / aitrainer / Gdx / libgdx / Exception / Error) ==="
adb logcat -d -v time | grep -E "AndroidRuntime|FATAL|DEBUG|aitrainer|AiTrainer|Gdx|libgdx|GLThread|SoundPool|FreeType|Exception|Error|SIGSEGV|SIGABRT|backtrace" | tail -n 250 || true

FINAL_FOCUS=$(adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true)

if [ -z "$PID" ]; then
  echo "FAIL: com.aitrainer.game process died!"
  exit 1
fi

if ! echo "$FINAL_FOCUS" | grep -q "AndroidLauncher"; then
  echo "FAIL: App never reached AndroidLauncher (focus=$FINAL_FOCUS)"
  exit 1
fi

if ! echo "$ERROR_LOG" | grep -q "No such file or directory" && [ -n "$ERROR_LOG" ]; then
  echo "FAIL: Non-empty internal error.log detected!"
  exit 1
fi

echo "PASS: AndroidLauncher is alive and focused (PID=$PID)"
