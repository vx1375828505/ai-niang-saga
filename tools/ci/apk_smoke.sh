#!/usr/bin/env bash
# 安卓启动冒烟测试：装包 → 开场视频 → 点「跳过」→ 等 25 秒，游戏进程还在才算过。
# 失败时把崩溃栈（logcat + 游戏自己的 error.log）打到日志里。
set -u
APK="$1"
PKG=com.aitrainer.game
OUT=smoke
mkdir -p "$OUT"
adb install -r "$APK" || exit 1
adb logcat -c
adb shell am start -W -n "$PKG/.OpeningActivity"
sleep 6
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null 2>&1
B=$(grep -oE 'text="(Skip|跳过|跳過)[^"]*"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' "$OUT/ui.xml" | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' | head -1)
if [ -n "$B" ]; then
  # bounds 形如 [x1,y1][x2,y2]
  read X1 Y1 X2 Y2 <<<"$(echo "$B" | sed -E 's/\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]/\1 \2 \3 \4/')"
  echo "skip button at $B"
  adb shell input tap $(( (X1+X2)/2 )) $(( (Y1+Y2)/2 ))
else
  echo "skip button not found, waiting for the movie to end"
fi
sleep 25
adb shell screencap -p /sdcard/after.png && adb pull /sdcard/after.png "$OUT/after-skip.png" >/dev/null
PID=$(adb shell pidof "$PKG" | tr -d '\r')
TOP=$(adb shell dumpsys activity activities | grep -E "topResumedActivity|mResumedActivity" | head -2)
echo "pid=$PID"
echo "$TOP"
adb logcat -d > "$OUT/logcat.txt"
echo "===== crash lines ====="
grep -nE "FATAL EXCEPTION|AndroidRuntime|GdxRuntimeException|Exception|Error|libGDX|Gdx" "$OUT/logcat.txt" | grep -vE "SELinux|audit" | head -120
echo "===== game error.log ====="
adb shell run-as "$PKG" cat files/logs/error.log | tail -80
if [ -z "$PID" ] || ! echo "$TOP" | grep -q AndroidLauncher; then
  echo "SMOKE FAILED: game is not running after Skip"
  exit 1
fi
echo "SMOKE OK"
