#!/usr/bin/env bash
# Kịch bản phát nền: mở video -> Home (app xuống nền) -> dừng từ media session (= nút trên thanh thông báo)
# -> chờ N giây -> phát tiếp từ thông báo -> đo thời gian tới khi PLAYING. Dùng: bash stream-test-bg.sh [videoId] [pauseSeconds]
export MSYS_NO_PATHCONV=1
ROOT="M:/LF/revanced-build"; ADB="$ROOT/tools/platform-tools-dl/platform-tools/adb.exe"
VID="${1:-aqz-KE-bpKQ}"; PAUSE="${2:-60}"; PKG=app.revanced.android.youtube
"$ADB" wait-for-device
echo "device: $("$ADB" shell getprop ro.product.model) | app: $("$ADB" shell dumpsys package $PKG | grep -m1 versionName | tr -d ' \r')"
"$ADB" shell svc power stayon usb >/dev/null; "$ADB" shell cmd statusbar collapse >/dev/null 2>&1
now_ms() { "$ADB" shell cat /proc/uptime | awk '{printf "%d", $1*1000}'; }
ps() { "$ADB" shell dumpsys media_session 2>/dev/null | tr -d '\r' | grep -A25 "package=$PKG" | grep -m1 -oE 'state=[A-Z_]+\([0-9]+\), position=[0-9-]+, buffered position=[0-9-]+, speed=[0-9.]+, updated=[0-9]+' \
  | sed -E 's/state=([A-Z_]+)\([0-9]+\), position=([0-9-]+), buffered position=[0-9-]+, speed=[0-9.]+, updated=([0-9]+)/\1 \2 \3/'; }
trace() { local since=$1 limit=$2 last="" t0=$(date +%s) line
  while [ $(( $(date +%s) - t0 )) -lt "$limit" ]; do line=$(ps); set -- $line
    if [ "$line" != "$last" ]; then echo "   t+$(( $(date +%s) - t0 ))s  $1 pos=$2 updated=$3"; last="$line"; fi
    if [ "$1" = "PLAYING" ] && [ -n "$3" ] && [ "$3" -gt "$since" ]; then echo "$3"; return 0; fi; sleep 0.5; done; return 1; }
pid() { "$ADB" shell pidof $PKG | tr -d '\r'; }
echo "== nền/pin: standby-bucket=$("$ADB" shell am get-standby-bucket $PKG | tr -d '\r')  bg-restricted=$("$ADB" shell cmd appops get $PKG RUN_ANY_IN_BACKGROUND | tr -d '\r')"

echo "== 1) mở video $VID"
"$ADB" shell am force-stop $PKG; sleep 1; T0=$(now_ms)
"$ADB" shell am start -a android.intent.action.VIEW -d "https://www.youtube.com/watch?v=$VID" -p $PKG >/dev/null 2>&1
R=$(trace "$T0" 120); up=$(echo "$R" | tail -1); echo "$R" | grep -v '^[0-9]*$'
[ -n "$up" ] && [ "$up" -gt 0 ] 2>/dev/null && echo "   => bắt đầu phát sau $(( up - T0 )) ms" || { echo "   => KHÔNG PHÁT"; exit 2; }
sleep 8
echo "== 2) bấm Home (app xuống nền, phát nền) — pid $(pid)"
"$ADB" shell am start -a android.intent.action.MAIN -c android.intent.category.HOME >/dev/null 2>&1; sleep 5
echo "   sau 5 s ở nền: $(ps)  pid=$(pid)"
echo "== 3) dừng từ thông báo, chờ $PAUSE s"
"$ADB" shell cmd media_session dispatch pause; sleep 2; echo "   $(ps)"; sleep $((PAUSE-2))
echo "   trước khi phát tiếp: pid=$(pid) focus=$("$ADB" shell dumpsys window | grep -m1 -oE 'mCurrentFocus=.*' | cut -c1-80)"
echo "== 4) phát tiếp từ thông báo"
T1=$(now_ms); "$ADB" shell cmd media_session dispatch play
R=$(trace "$T1" 120); up=$(echo "$R" | tail -1); echo "$R" | grep -v '^[0-9]*$'
[ -n "$up" ] && [ "$up" -gt 0 ] 2>/dev/null && echo "   => phát tiếp sau $(( up - T1 )) ms" || echo "   => KHÔNG PHÁT TIẾP trong 120 s"
set -- $(ps); p1=$2; sleep 10; "$ADB" shell cmd media_session dispatch pause; sleep 1; set -- $(ps); p2=$2
echo "   kiểm tra tiến độ: sau 10 s phát, vị trí $p1 -> $p2 ms (kỳ vọng +~10000); pid=$(pid)"
echo "== logcat liên quan (spoof/kill/network)"
"$ADB" logcat -d -t 400 2>/dev/null | grep -iE "revanced.*(Spoof|Stream|fetch|client)|Killing .*$PKG|$PKG.*(died|frozen|freez)|ProcessSceneCleaner.*$PKG|MiuiMemory.*$PKG" | cut -c1-180 | tail -15
