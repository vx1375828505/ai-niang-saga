#!/usr/bin/env bash
set -euo pipefail

PKG="com.aitrainer.game"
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

tap_skip_button() {
  local skip_coords=""
  if adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; then
    skip_coords=$(adb shell cat /sdcard/ui.xml 2>/dev/null | python3 -c '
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

  if [ -n "$skip_coords" ]; then
    echo "=== Tapping Skip button at $skip_coords (from uiautomator) ==="
    adb shell input tap $skip_coords
  else
    echo "=== Tapping Skip button at fallback 910 175 ==="
    adb shell input tap 910 175
  fi
}

check_health() {
  local label="$1"
  local pid
  pid=$(adb shell pidof "$PKG" || true)
  echo "=== [$label] App PID: '$pid' ==="

  local error_log
  error_log=$(adb shell run-as "$PKG" cat files/logs/error.log 2>&1 || true)
  echo "=== [$label] Internal error.log ==="
  echo "$error_log"

  local final_focus
  final_focus=$(adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true)
  echo "=== [$label] Focus: $final_focus ==="

  local crash_log
  crash_log=$(adb logcat -d -v time | grep -E "FATAL EXCEPTION|E/AndroidRuntime|SIGSEGV|SIGABRT|Force finishing activity $PKG|WIN DEATH.*$PKG|Process $PKG .* has died" | grep -E "$PKG|\( *${pid:-NONE}\)|Force finishing activity $PKG|WIN DEATH.*$PKG|Process $PKG .* has died" || true)

  if [ -z "$pid" ] || ! echo "$final_focus" | grep -q "AndroidLauncher" || echo "$error_log" | grep -qE '\] (闪退|报错)'; then
    echo "=== [$label] Filtered logcat diagnostics ==="
    adb logcat -d -v time | grep -E "AndroidRuntime|FATAL|DEBUG|aitrainer|AiTrainer|Gdx|libgdx|GLThread|SoundPool|FreeType|Exception|Error|SIGSEGV|SIGABRT|backtrace" | tail -n 250 || true
    if [ -z "$pid" ]; then
      echo "FAIL [$label]: $PKG process died!"
      exit 1
    fi
    if ! echo "$final_focus" | grep -q "AndroidLauncher"; then
      echo "FAIL [$label]: App never reached AndroidLauncher!"
      exit 1
    fi
    if echo "$error_log" | grep -qE '\] (闪退|报错)'; then
      echo "FAIL [$label]: Crash or error entry detected in internal error.log!"
      exit 1
    fi
  fi

  if [ -n "$crash_log" ]; then
    echo "=== [$label] Crash lines in logcat ==="
    echo "$crash_log"
    echo "FAIL [$label]: Crash detected in logcat!"
    exit 1
  fi

  echo "PASS [$label]: AndroidLauncher alive & clean (PID=$pid)"
}

run_scenario() {
  local label="$1"
  local tap_center="$2"

  adb logcat -c
  dismiss_anr
  echo "========================================"
  echo "=== Scenario: $label ==="
  echo "========================================"
  adb shell am start -W -n "$PKG/.OpeningActivity"
  sleep 3
  dismiss_anr

  echo "=== [$label] Focus before Skip ==="
  adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true

  tap_skip_button

  echo "=== [$label] Waiting 9s for AndroidLauncher ==="
  for i in 1 2 3; do
    sleep 3
    dismiss_anr
    local cur_focus
    cur_focus=$(adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true)
    echo "--- [$label] t=$((i*3))s focus ---"
    echo "$cur_focus"
  done

  if [ "$tap_center" = "yes" ]; then
    mkdir -p build/emulator_evidence
    echo "=== [$label] Recording plaza HD-2D walk & exercising MAP/UI rendering ==="
    adb shell rm -f /sdcard/hd2d_plaza_walk.mp4 || true
    adb shell screenrecord --bit-rate 2000000 --time-limit 12 /sdcard/hd2d_plaza_walk.mp4 >/dev/null 2>&1 &
    local rec_pid=$!
    sleep 1
    adb shell input tap 540 1100
    sleep 2
    adb shell input tap 380 1180
    sleep 2
    adb shell input tap 700 1240
    sleep 2
    adb shell input tap 540 1300
    sleep 2
    adb exec-out screencap -p > build/emulator_evidence/plaza_map.png || true
    wait "$rec_pid" 2>/dev/null || true
    adb pull /sdcard/hd2d_plaza_walk.mp4 build/emulator_evidence/hd2d_plaza_walk.mp4 >/dev/null 2>&1 || true
    ls -lh build/emulator_evidence/ || true
    echo "=== [$label] Emulator gfxinfo & meminfo snapshot (non-blocking telemetry) ==="
    {
      echo "=== gfxinfo ($label) ==="
      adb shell dumpsys gfxinfo "$PKG" | grep -E "Total frames rendered|Janky frames|percentile" || true
      echo "=== meminfo ($label) ==="
      adb shell dumpsys meminfo "$PKG" | grep -E "TOTAL PSS|TOTAL:" | head -n 4 || true
    } | tee build/emulator_evidence/perf_summary.txt
  fi

  check_health "$label"
}

write_prefs() {
  adb shell "run-as $PKG mkdir -p shared_prefs"
  adb shell "run-as $PKG sh -c 'cat > shared_prefs/ai_trainer_save.xml'"
}

# Scenario 1: Fresh install in Simplified Chinese (CREATE scene)
adb shell pm clear "$PKG" >/dev/null
write_prefs <<'EOF'
<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <string name="lang">zh-Hans</string>
</map>
EOF
run_scenario "zh-Hans-fresh-CREATE" "no"

# Scenario 2: Upgrade with existing save in Simplified Chinese (direct to MAP scene)
adb shell am force-stop "$PKG"
adb shell "run-as $PKG rm -f files/logs/error.log" || true
write_prefs <<'EOF'
<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map>
    <string name="lang">zh-Hans</string>
    <string name="name">测试训练师</string>
    <string name="playerId">smoke-test-001</string>
    <int name="ep" value="1" />
    <int name="q" value="2" />
    <int name="teamLv" value="7" />
    <string name="starter">gpt</string>
    <int name="px" value="14" />
    <int name="py" value="20" />
    <string name="party">gpt:7:120|doubao:7:120</string>
</map>
EOF
run_scenario "zh-Hans-existing-save-MAP" "yes"

echo "ALL EMULATOR SMOKE SCENARIOS PASSED!"
