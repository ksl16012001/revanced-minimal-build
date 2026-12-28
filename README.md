# ReVanced build env (Windows, offline)

Môi trường tự build YouTube ReVanced từ source chính thức, không phụ thuộc ReVanced Manager hay API.

## Tình trạng nguồn (16/10/2026)

| Thành phần | Nguồn | Ghi chú |
|---|---|---|
| ReVanced CLI 6.0.0 | github.com/ReVanced/revanced-cli (release) | `tools\revanced-cli-6.0.0-all.jar` |
| ReVanced Patches | gitlab.com/revanced/revanced-patches (source) | GitHub repo bị DMCA (HTTP 451) từ 24/03/2026, mirror GitLab **không** đính kèm file `.rvp`, `api.revanced.app` chặn client ngoài trình duyệt → phải tự build |
| GmsCore (MicroG) 0.3.13.2 | github.com/ReVanced/GmsCore (release) | `tools\app.revanced.android.gms-250932004-signed.apk` |
| JDK 17 | đã có sẵn trên máy | `C:\Program Files\Java\jdk-17` |
| Android SDK | dl.google.com (cmdline-tools) | `tools\android-sdk` (platforms 34/36, build-tools 34/36) |
| adb | platform-tools | `tools\platform-tools-dl\platform-tools\adb.exe` |

## Cấu trúc

```
revanced-build\
  build-patches.ps1   build patches.rvp từ src\ (nhánh dev mặc định)
  build-apk.ps1       patch APK YouTube gốc -> out\*-revanced.apk
  src\                clone gitlab revanced-patches (settings.gradle.kts đã vá để dùng mavenLocal)
  deps\               source các thư viện ReVanced (plugin, multidexlib2, patcher, Apktool) – tham khảo
  tools\              CLI, GmsCore, Android SDK, adb, patch-settings.py
  apk\                ĐẶT APK YouTube gốc vào đây
  out\                patches.rvp + APK đã patch
  keys\               keystore ký APK (tự tạo lần đầu, giữ lại)
  .gradle-home\       cache Gradle riêng của env
```

## Quy trình

1. **Build patches** (lần đầu ~5–10 phút):
   ```powershell
   .\build-patches.ps1            # nhánh dev, hỗ trợ YouTube 20.14.43 … 20.40.45
   ```
2. **Lấy APK YouTube gốc** đúng phiên bản được hỗ trợ (xem `.\build-apk.ps1` không tham số để in danh sách).
   Lấy từ APKMirror bản *APK* nodpi (không phải bundle `.apkm`/`.apks`), hoặc từ điện thoại đã cài đúng bản:
   ```powershell
   tools\platform-tools-dl\platform-tools\adb.exe shell pm path com.google.android.youtube
   tools\platform-tools-dl\platform-tools\adb.exe pull /data/app/.../base.apk apk\youtube.apk
   ```
   (nếu `pm path` trả nhiều file split thì bản đó không dùng trực tiếp được, cần bản APK đầy đủ.)
   Đặt file vào `apk\`.
3. **Patch**:
   ```powershell
   .\build-apk.ps1                          # ra out\<tên>-revanced.apk
   .\build-apk.ps1 -Install                 # patch rồi cài luôn qua adb
   .\build-apk.ps1 -ListPatches             # xem patch + option
   .\build-apk.ps1 -Enable "Custom branding" -Disable "Hide Shorts components"
   ```
4. Cài **GmsCore** trước (`tools\app.revanced.android.gms-250932004-signed.apk`), rồi cài APK đã patch.

## Vì sao build offline được (không cần GitHub Packages token)

`revanced-patches` phụ thuộc 2 artifact chỉ phát hành trên GitHub Packages (cần PAT `read:packages`):

- `app.revanced.patches` gradle plugin `1.0.0-dev.10` → **build từ source** `deps\revanced-patches-gradle-plugin` (tag v1.0.0-dev.10, bỏ bước ký GPG) → `publishToMavenLocal`.
- `app.revanced:patcher:22.0.0` → **không build** (cần `apktool-lib 2.10.1.1` mà fork Apktool đã mất lịch sử). Thay vào đó cài thẳng `revanced-cli-6.0.0-all.jar` vào `~\.m2\repository\app\revanced\patcher\22.0.0\patcher-22.0.0.jar`: jar này gói sẵn Patcher 22.0.0 (không relocate) + apktool-lib + multidexlib2 + smali. Patches chỉ cần nó làm compile classpath; `.rvp` không shade dependency.
- `app.revanced:multidexlib2:3.0.3.r3` build từ `deps\multidexlib2` (dự phòng, không bắt buộc).

`src\settings.gradle.kts` được vá (xem `tools\patch-settings.py`) để `mavenLocal()` đứng đầu và bỏ repo `githubPackages`.

Khi lên CLI/patcher mới: tải CLI mới, cài lại vào `~\.m2` với đúng version patcher mà `src\gradle\libs.versions.toml` yêu cầu, và build lại plugin nếu `settings.gradle.kts` nâng version plugin.

## Đã chạy thực tế (16/10/2026, Xiaomi 2602BPC18G, arm64)

- YouTube trên máy là **21.03.36** (system app, APK đơn tại `/product/app/YouTube/YouTube.apk`), chưa có trong danh sách hỗ trợ (tối đa 20.40.45) → patch với `-f`.
  Bản đầy đủ: 2 patch thất bại (`Seekbar`, `Theme`), còn lại OK. Bản tối giản đã cài máy:
  ```powershell
  .\build-apk.ps1 -Apk apk\youtube-21.03.36.apk -Force -Install `
      -Exclusive -Enable "Hide ads","Video ads","Remove background playback restrictions","GmsCore support","Spoof video streams","Fix oversized saved state"
  ```
  (hoặc lệnh java tương đương trong `out\patch-21.03.36-minimal.log`). Kết quả: `out\youtube-21.03.36-revanced-minimal.apk`, package `app.revanced.android.youtube`.
- CLI phải chạy bằng **OpenJDK** (`tools\jdk-17-temurin`): Oracle JDK báo `JCE cannot authenticate the provider BC` khi tạo keystore/ký.
- Kéo APK từ máy trong Git Bash cần `MSYS_NO_PATHCONV=1` (nếu không `/product/...` bị đổi thành đường dẫn Git).

## Đo phát/dừng/phát tiếp (`tools\stream-test.sh`)

```bash
bash tools/stream-test.sh            # video Big Buck Bunny, dừng 30 s
bash tools/stream-test.sh <videoId> 300
```
Đo bằng mốc `updated` của `dumpsys media_session` (thời điểm đổi trạng thái BUFFERING/PLAYING trên máy), vị trí chỉ đọc lúc bấm dừng. Xiaomi chặn `input keyevent` qua adb nếu chưa bật "USB debugging (Security settings)", nên script dùng `cmd media_session dispatch`. Cần bật "Cài đặt qua USB" để `adb install`. Kết quả 17/10/2026 trên 2201122G (Wi-Fi), bản 21.03.36 tối giản: bắt đầu phát 1,7–1,8 s; dừng 30 s → phát tiếp 0,14 s; không thấy kẹt.

## Kết quả điều tra "delay khi thoát app rồi phát tiếp từ thông báo" (17/10/2026, máy mới 2602BPC18G)

Script: `tools\stream-test-bg.sh <videoId> <giây dừng>` (mở video → Home → dừng từ media session → phát tiếp). PiP bật/tắt bằng `cmd appops set app.revanced.android.youtube PICTURE_IN_PICTURE allow|deny`.

| Ca | Video | PiP | Kết quả |
|---|---|---|---|
| A | ngắn (10 phút) | tắt | không crash, phát tiếp 85 ms |
| B | dài 41,8 h (RnHrmCjH_qo) | bật | không crash, nhưng vào PiP là stream nạp lại: BUFFERING ~20 s, vị trí lùi 11,9 s → 7,0 s |
| E1/E2 | dài | tắt | 1/2 lần **crash** khi Home: `TransactionTooLargeException`, saved state `watch_history_list_iterator` 564 KB rồi 1 042 KB → tiến trình chết, phải mở lại từ đầu |
| F | ngắn | tắt | không crash |
| C/D | dài, YouTube **gốc** 21.03.36 | bật / tắt | không crash (2 lần) |

Crash report: `out\crash-TransactionTooLarge-newphone.txt`. Lỗi nằm ở trạng thái lưu của màn hình xem (danh sách watch history quá lớn), xuất hiện với video siêu dài trên bản patch, chưa tái hiện trên bản gốc.

**Đã sửa bằng patch tự viết `Fix oversized saved state`** (`src\patches\src\main\kotlinppevanced\patches\youtube\miscix\savedstate\`, nhánh git `local/fixes`): đưa `null` vào khóa `watch_history_list_iterator` khi lưu trạng thái (chỗ khôi phục đã xử lý null). Kết quả G1–G3: 3/3 lần Home với PiP tắt không crash; H: phát nền tiếp tục, phát tiếp từ thông báo 78 ms. APK: `out\youtube-21.03.36-revanced-minimal-fix.apk` (đã cài máy mới). PiP đang bị tắt ở mức hệ thống trên máy mới: `cmd appops set app.revanced.android.youtube PICTURE_IN_PICTURE deny` (đổi `allow` để bật lại).

## Lưu ý

- `.rvp` tự build không có chữ ký PGP của ReVanced nên CLI cần `-b` (script đã thêm).
- Keystore trong `keys\` quyết định APK sau cập nhật đè được bản cũ; mất keystore là phải gỡ cài lại.
- Mã nguồn ReVanced theo GPL-3.0. APK YouTube gốc là của Google, env không tải và không phân phối nó.

## Custom Tube một file: nhúng MicroG và bỏ kiểm tra môi trường (25/12/2026)

Hai thay đổi tự viết trên nhánh `local/fixes`, mã ở `patch/`:

| Thay đổi | File | Tác dụng |
|---|---|---|
| Bỏ kiểm tra môi trường | `patch/no-env-check/SettingsPatch.kt.diff` | Gỡ phụ thuộc `checkEnvironmentPatch` khỏi bản vá Settings của YouTube. Hết hộp thoại "Checks failed / This app does not appear to be patched by you" khi APK không do ReVanced Manager cài hoặc đã patch lâu ngày |
| Bundle GmsCore | `patch/bundle-gmscore/` | Bản vá mới `Bundle GmsCore` (mặc định tắt). Chép APK MicroG vào `assets/revanced_gmscore.apk`, thêm quyền `REQUEST_INSTALL_PACKAGES`. Lần mở đầu, nếu máy chưa có MicroG, app tự gọi trình cài hệ thống (PackageInstaller), người dùng xác nhận một lần |

MicroG vẫn là ứng dụng riêng trên máy (`app.revanced.android.gms`); chỉ là không phải tải và cài tay file thứ hai.

Lệnh patch bản gộp (chạy trong `revanced-build\`):

```
tools\jdk-17-temurin\bin\java.exe -jar tools\revanced-cli-6.0.0-all.jar patch -p out\patches.rvp -b -f ^
  -o out\youtube-21.03.36-customtube-bundled.apk -t tmp ^
  --keystore keys\revanced.keystore --keystore-entry-alias revanced --keystore-entry-password revanced --purge --exclusive ^
  -e "Hide ads" -e "Video ads" -e "Remove background playback restrictions" -e "GmsCore support" ^
  -e "Spoof video streams" -e "Fix oversized saved state" ^
  -e "Custom branding" -O "App name=Custom Tube" ^
  -e "Bundle GmsCore" -O "GmsCore APK=<đường dẫn tuyệt đối tới app.revanced.android.gms-*.apk>" ^
  apk\youtube-21.03.36.apk
```

`-f` là bắt buộc với 21.03.36 vì "Spoof video streams" chỉ khai báo tương thích tới 20.40.45.

Đã kiểm tra tĩnh: 8 bản vá thành công (`logs/patch-21.03.36-customtube-bundled.log`), asset khớp MD5 với APK MicroG gốc, manifest có quyền cài, ký cùng keystore. **Chưa** chạy thử luồng tự cài MicroG trên máy thật.

## Luồng giả mạo mặc định: YouTube Studio (25/12/2026)

`patch/studio-default/default-client.diff` đổi client mặc định của "Spoof video streams" từ `ANDROID_REEL_NO_AUTH` sang `ANDROID_CREATOR` (hiện trong cài đặt là "Android Studio"), vì client không đăng nhập hay lỗi.

- Cần đăng nhập Google qua MicroG; chưa đăng nhập thì app rơi về client dự phòng.
- Không phát được livestream, không có HDR (giới hạn ghi trong mã nguồn ReVanced). Phát được video có nhạc và video gắn nhãn trẻ em.
- Nếu trước đó đã tự chọn client trong cài đặt ReVanced thì lựa chọn cũ được giữ.

**Chưa** đo phát thử trên máy thật.

## Giữ Nền: app cấp quyền chạy nền để sửa chậm thông báo (26/12/2026)

Thư mục [`bgkeeper/`](bgkeeper/) là một app Android riêng (không phải bản vá ReVanced), dùng Shizuku để bỏ tối ưu pin, cho chạy nền và tự khởi chạy cho app nhắn tin, mạng xã hội, GMS và MicroG trên HyperOS. APK ở Release `bgkeeper-v1.0`. **Chưa** chạy thử trên máy thật.

## Tắt hình trong hình (PiP) ngay trong APK (28/12/2026)

Bản vá tự viết `Disable picture-in-picture` (`patch/disable-pip/`, mặc định tắt, bật bằng `-e "Disable picture-in-picture"`): chèn `const/4 vX, 0x2` sau lời gọi `AppOpsManager.checkOpNoThrow("android:picture_in_picture", ...)`, để app luôn coi quyền PiP là bị từ chối. Tác dụng giống `cmd appops set <gói> PICTURE_IN_PICTURE deny` nhưng không mất khi cài lại hay flash ROM. Thoát app thì không hiện cửa sổ nổi, phát nền vẫn tiếp tục.

Đã kiểm tra tĩnh: 8/8 và 9/9 bản vá thành công (`logs/patch-21.03.36-customtube-nopip*.log`), mã trong APK đầu ra đã được ghi đè đúng chỗ. **Chưa** phát thử trên máy thật; nếu hệ thống tự vào PiP không qua bước kiểm tra này thì tắt thêm ở Cài đặt, Ứng dụng, mục "Hình trong hình".
