# Giữ Nền (BgKeeper)

App Android nhỏ cấp quyền chạy nền cho app nhắn tin và mạng xã hội để thông báo không bị chậm trên HyperOS. Không cần root, dùng [Shizuku](https://github.com/RikkaApps/Shizuku) để chạy lệnh với quyền shell.

Với mỗi app đã chọn, cùng dịch vụ Google (GMS, GSF) và MicroG nếu có:

| Việc | Lệnh |
|---|---|
| Bỏ tối ưu pin | `dumpsys deviceidle whitelist +<gói>` |
| Cho chạy nền | `cmd appops set <gói> RUN_IN_BACKGROUND allow`, `RUN_ANY_IN_BACKGROUND allow` |
| Tự khởi chạy (MIUI) | `cmd appops set <gói> 10008 allow` |
| Mở từ nền (MIUI) | `cmd appops set <gói> 10021 allow` |
| Mức ưu tiên | `am set-standby-bucket <gói> active` |

Tính năng: chọn sẵn app nhắn tin/mạng xã hội đang cài, nút Cấp quyền / Kiểm tra / Hoàn tác, tự cấp lại mỗi khi Shizuku khởi động, giữ lâu vào app để mở trang cài đặt pin, nút mở trang Tự khởi chạy của HyperOS.

## Dùng

1. Cài Shizuku, bật Gỡ lỗi không dây và khởi động Shizuku.
2. Cài `GiuNen-1.0-debug.apk` (ở mục Releases), mở lên, bấm **Cấp quyền**.

## Build

```
gradlew.bat :app:assembleDebug
```

Cần JDK 17 và Android SDK platform 36 (tạo `local.properties` với `sdk.dir=...`).

## Script adb

`notif-fix.sh diag | apply | undo` làm cùng việc từ máy tính qua adb, kèm phần chẩn đoán kênh đẩy Google.

## Trạng thái

**Chưa** cài và chạy thử trên máy thật. Chưa biết HyperOS 4 CN có chấp nhận các lệnh appops 10008/10021 hay không; nhật ký trong app ghi rõ lệnh nào bị từ chối.
