# Bản build tối giản (minimal) – YouTube ReVanced 21.03.36

Patch áp dụng (`--exclusive`): Hide ads, Video ads, Remove background playback restrictions, GmsCore support, Spoof video streams, **Fix oversized saved state** (patch tự viết, xem `patch/`).

File trong Release:
- `youtube-21.03.36-revanced-minimal-fix.apk` – bản khuyên dùng (có fix crash khi thoát app với video dài, PiP tắt)
- `youtube-21.03.36-revanced-minimal.apk` – bản không có patch fix
- `patches-6.1.1-dev.4-local.rvp` – patches tự build từ GitLab dev + patch fix (dùng với ReVanced CLI, cần `-b`)

Cài GmsCore (MicroG của ReVanced) trước: https://github.com/ReVanced/GmsCore/releases

Package: `app.revanced.android.youtube`, chạy song song YouTube gốc. Ký bằng keystore riêng của tác giả repo.
