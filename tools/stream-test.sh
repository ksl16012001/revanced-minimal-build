#!/usr/bin/env bash
# Đo thời gian bắt đầu phát và phát tiếp sau khi dừng của YouTube ReVanced trên máy đang cắm.
# Dùng: bash stream-test.sh [videoId] [pauseSeconds]
# Cách đo: dumpsys media_session cho state + mốc "updated" (elapsedRealtime của máy) -> thời điểm đổi trạng thái chính xác.
export MSYS_NO_PATHCONV=1
ROOT="M:/LF/revanced-build"
ADB="$ROOT/tools/platform-tools-dl/platform-tools/adb.exe"
VID="${1:-aqz-KE-bpKQ}"
PAUSE="${2:-30}"
PKG=app.revanced.android.youtube

"$ADB" wait-for-device
echo "device: $("$ADB" shell getprop ro.product.model) | app: $("$ADB" shell dumpsys package $PKG | grep -m1 versionName | tr -d ' \r')"
"$ADB" shell svc power stayon usb >/dev/null
"$ADB" shell cmd statusbar collapse >/dev/null 2>&1
now_ms() { "$ADB" shell cat /proc/uptime | awk '{printf "%d", $1*1000}'; }
# in: "STATE position updated"
ps() { "$ADB" shell dumpsys media_session 2>/dev/null | tr -d '\r' | grep -A25 "package=$PKG" | grep -m1 -oE 'state=[A-Z_]+\([0-9]+\), position=[0-9-]+, buffered position=[0-9-]+, speed=[0-9.]+, updated=[0-9]+' \
  | sed -E 's/state=([A-Z_]+)\([0-9]+\), position=([0-9-]+), buffered position=[0-9-]+, speed=[0-9.]+, updated=([0-9]+)/\1 \2 \3/'; }
trace() { # theo dõi tới khi PLAYING với updated > $1; in chuỗi trạng thái; trả về mốc updated
  local since=$1 limit=$2 last="" t0=$(date +%s) line
  while [ $(( $(date +%s) - t0 )) -lt "$limit" ]; do
    line=$(ps); set -- $line
    if [ "$line" != "$last" ]; then echo "   t+$(( $(date +%s) - t0 ))s  $1 pos=$2 updated=$3"; last="$line"; fi
    if [ "$1" = "PLAYING" ] && [ -n "$3" ] && [ "$3" -gt "$since" ]; then echo "$3"; return 0; fi
    sleep 0.5
  done; return 1
}

echo "== 1) mở video $VID"
"$ADB" shell am force-stop $PKG; sleep 1
T0=$(now_ms)
"$ADB" shell am start -a android.intent.action.VIEW -d "https://www.youtube.com/watch?v=$VID" -p $PKG >/dev/null 2>&1
R=$(trace "$T0" 120); up=$(echo "$R" | tail -1)
if [ -n "$up" ] && [ "$up" -gt 0 ] 2>/dev/null; then echo "   => bắt đầu phát sau $(( up - T0 )) ms"; else echo "   => KHÔNG PHÁT trong 120 s"; "$ADB" exec-out screencap -p > "$ROOT/out/stream-test-fail.png"; exit 2; fi
echo "$R" | grep -v '^[0-9]*$'

sleep 15
echo "== 2) dừng $PAUSE s"
"$ADB" shell cmd media_session dispatch pause; sleep 2; echo "   $(ps)"; sleep $((PAUSE-2))
echo "== 3) phát tiếp"
T1=$(now_ms)
"$ADB" shell cmd media_session dispatch play
R=$(trace "$T1" 120); up=$(echo "$R" | tail -1)
echo "$R" | grep -v '^[0-9]*$'
if [ -n "$up" ] && [ "$up" -gt 0 ] 2>/dev/null; then echo "   => phát tiếp sau $(( up - T1 )) ms"; else echo "   => KHÔNG PHÁT TIẾP trong 120 s"; fi
# kiểm tra vị trí có thực sự tiến sau 10 s
set -- $(ps); p1=$2; sleep 10
"$ADB" exec-out screencap -p > "$ROOT/out/stream-test.png"; echo "ảnh: out/stream-test.png"
"$ADB" shell cmd media_session dispatch pause; sleep 1; set -- $(ps); p2=$2
echo "   kiểm tra tiến độ: sau 10 s phát, vị trí $p1 -> $p2 ms (kỳ vọng +~10000)"
