#!/usr/bin/env bash
# Chẩn đoán và sửa chậm thông báo trên HyperOS (không root), chạy qua adb.
#   notif-fix.sh diag  [serial]            chỉ đọc, không đổi gì
#   notif-fix.sh apply [serial] [pkg ...]  cấp quyền chạy nền (mặc định: mọi app bên thứ 3 + GMS/GSF)
#   notif-fix.sh undo  [serial] [pkg ...]  trả về mặc định
export MSYS_NO_PATHCONV=1
ADB="${ADB:-adb}"   # đặt biến ADB nếu adb không có trong PATH
MODE="${1:-diag}"; shift || true
S="$1"; if [ -z "$S" ] || ! "$ADB" devices | grep -q "^$S"; then S=$("$ADB" devices | awk 'NR>1 && $2=="device"{print $1; exit}'); else shift; fi
[ -z "$S" ] && { echo "KHÔNG CÓ MÁY TRÊN ADB"; exit 1; }
A="$ADB -s $S"
sh() { $A shell "$@" 2>&1 | tr -d '\r'; }
GOOGLE="com.google.android.gms com.google.android.gsf"
PKGS="$*"; [ -z "$PKGS" ] && PKGS="$(sh pm list packages -3 | sed 's/package://') $GOOGLE"

diag() {
  echo "=== máy: $(sh getprop ro.product.model) | $(sh getprop ro.build.version.incremental) | Android $(sh getprop ro.build.version.release)"
  echo "=== doze"; sh dumpsys deviceidle | grep -E 'mState=|mLightState=|mDeepEnabled|mLightEnabled'
  echo "=== tiết kiệm pin: low_power=$(sh settings get global low_power) | DNS riêng: $(sh settings get global private_dns_mode) $(sh settings get global private_dns_specifier)"
  echo "=== kênh đẩy Google (mtalk :5228)"
  sh dumpsys activity service com.google.android.gms/.gcm.GcmService | grep -iE 'connected|heartbeat|last (connect|ping)|mcs|network' | head -12
  sh dumpsys connectivity | grep -iE 'keepalive|5228' | head -5
  echo "=== GMS / GSF / Play"; for p in $GOOGLE com.android.vending; do echo "  $p: $(sh dumpsys package $p | grep -m1 -E 'versionName' | xargs) $(sh dumpsys package $p | grep -m1 -oE 'enabled=[0-9]') bucket=$(sh am get-standby-bucket $p)"; done
  echo "=== tài khoản Google: $(sh dumpsys account | grep -c 'type=com.google')"
  WL=$(sh dumpsys deviceidle whitelist)
  echo "=== từng app: whitelist pin | chạy nền | tự khởi chạy (MIUI 10008) | bucket | đang chạy"
  for p in $PKGS; do
    w=không; echo "$WL" | grep -q ",$p," && w=có
    bg=$(sh cmd appops get $p RUN_ANY_IN_BACKGROUND | grep -oE 'allow|ignore|deny|default' | head -1)
    as=$(sh cmd appops get $p 10008 | grep -oE 'allow|ignore|deny|default' | head -1)
    run=$(sh pidof $p); echo "  $p | wl=$w | bg=${bg:-default} | autostart=${as:-?} | bucket=$(sh am get-standby-bucket $p) | pid=${run:-không chạy}"
  done
}

apply() {
  for p in $PKGS; do
    r1=$(sh dumpsys deviceidle whitelist +$p | head -1)
    r2=$(sh cmd appops set $p RUN_IN_BACKGROUND allow); r3=$(sh cmd appops set $p RUN_ANY_IN_BACKGROUND allow)
    r4=$(sh cmd appops set $p 10008 allow)   # MIUI: tự khởi chạy
    r5=$(sh cmd appops set $p 10021 allow)   # MIUI: mở từ nền
    r6=$(sh am set-standby-bucket $p active)
    echo "  $p | wl: ${r1:-ok} | bg: ${r2:-ok}${r3:+ / $r3} | autostart: ${r4:-ok} | bgstart: ${r5:-ok} | bucket: ${r6:-ok}"
  done
}

undo() {
  for p in $PKGS; do
    sh dumpsys deviceidle whitelist -$p >/dev/null
    for op in RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND 10008 10021; do sh cmd appops set $p $op default >/dev/null; done
    echo "  $p đã trả về mặc định"
  done
}

case "$MODE" in diag) diag;; apply) apply; echo; diag;; undo) undo;; *) echo "dùng: diag | apply | undo"; exit 2;; esac
