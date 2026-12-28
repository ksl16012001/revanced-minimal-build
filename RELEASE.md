# Bản build tối giản (minimal) – YouTube ReVanced 21.03.36

Patch áp dụng (`--exclusive`): Hide ads, Video ads, Remove background playback restrictions, GmsCore support, Spoof video streams, **Fix oversized saved state** (patch tự viết, xem `patch/`).

File trong Release:
- `youtube-21.03.36-revanced-minimal-fix.apk` – bản khuyên dùng (có fix crash khi thoát app với video dài, PiP tắt)
- `youtube-21.03.36-revanced-minimal.apk` – bản không có patch fix
- `patches-6.1.1-dev.4-local.rvp` – patches tự build từ GitLab dev + patch fix (dùng với ReVanced CLI, cần `-b`)

Cài GmsCore (MicroG của ReVanced) trước: https://github.com/ReVanced/GmsCore/releases

Package: `app.revanced.android.youtube`, chạy song song YouTube gốc. Ký bằng keystore riêng của tác giả repo.

# v1.2.0 – Custom Tube một file (MicroG nhúng sẵn, không còn "Checks failed")

- `youtube-21.03.36-customtube-bundled.apk` – Custom Tube kèm MicroG bên trong (224 MB). Lần mở đầu tự gọi cài MicroG nếu máy chưa có. Luồng tự cài chưa được thử trên máy thật.
- `youtube-21.03.36-customtube-nocheck.apk` – Custom Tube không nhúng MicroG (123 MB), đã bỏ kiểm tra môi trường. Cần cài MicroG riêng.
- `patches-6.1.1-dev.4-local.rvp` – patches tự build, có thêm bản vá `Bundle GmsCore` và đã gỡ kiểm tra môi trường.

Cả hai APK ký cùng keystore với các bản trước nên cài đè được.

# v1.3.0 – Custom Tube, luồng mặc định YouTube Studio

- `youtube-21.03.36-customtube-studio-bundled.apk` – Custom Tube kèm MicroG bên trong (224 MB), client giả mạo mặc định là YouTube Studio.
- `youtube-21.03.36-customtube-studio.apk` – như trên, không kèm MicroG (123 MB).
- `patches-6.1.1-dev.4-local.rvp` – patches tự build tương ứng.

Client YouTube Studio cần đăng nhập Google qua MicroG, không phát livestream và không có HDR. Chưa đo phát thử trên máy thật. Ký cùng keystore với các bản trước nên cài đè được.

# v1.4.0 – Custom Tube tắt hình trong hình (PiP)

- `youtube-21.03.36-customtube-nopip-bundled.apk` – Custom Tube kèm MicroG (224 MB), đã tắt PiP trong app.
- `youtube-21.03.36-customtube-nopip.apk` – như trên, không kèm MicroG (123 MB).
- `patches-6.1.1-dev.4-local.rvp` – patches tự build, có thêm bản vá `Disable picture-in-picture`.

Giữ các thay đổi của v1.3.0 (client mặc định YouTube Studio, bỏ kiểm tra môi trường). Chưa phát thử trên máy thật. Ký cùng keystore với các bản trước nên cài đè được.
