# Patch YouTube APK gốc thành YouTube ReVanced bằng ReVanced CLI 6.0.0 + patches tự build.
# Dùng:  .\build-apk.ps1                       (patch mặc định, tự tìm apk\youtube*.apk)
#        .\build-apk.ps1 -Apk apk\youtube-20.40.45.apk -Install
#        .\build-apk.ps1 -ListPatches           (xem danh sách patch áp dụng cho YouTube)
#        .\build-apk.ps1 -Enable "Custom branding" -Disable "Hide Shorts components"
param(
    [string]$Apk,
    [string]$Patches = "$PSScriptRoot\out\patches.rvp",
    [string]$Out,
    [string[]]$Enable = @(),
    [string[]]$Disable = @(),
    [switch]$Install,        # cài thẳng qua adb vào máy đang kết nối
    [switch]$ListPatches,
    [switch]$Exclusive,      # chỉ áp các patch trong -Enable (và phụ thuộc của chúng)
    [switch]$Force           # bỏ kiểm tra phiên bản YouTube tương thích (không khuyến khích)
)
$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
$Java = "$Root\tools\jdk-17-temurin\bin\java.exe"   # OpenJDK: Oracle JDK từ chối provider BouncyCastle trong jar CLI khi ký
$Cli = "$Root\tools\revanced-cli-6.0.0-all.jar"
$env:PATH = "$Root\tools\platform-tools-dl\platform-tools;$env:PATH"

if (-not (Test-Path $Patches)) { throw "Chưa có $Patches. Chạy .\build-patches.ps1 trước." }

if ($ListPatches) {
    & $Java -jar $Cli list-patches -p $Patches -b --descriptions --packages --versions --options
    exit $LASTEXITCODE
}

if (-not $Apk) {
    $cand = Get-ChildItem "$Root\apk\*.apk" -ErrorAction SilentlyContinue | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if (-not $cand) {
        Write-Host "Chưa có APK YouTube gốc trong $Root\apk\." -ForegroundColor Yellow
        Write-Host "Tải bản 'APK' (nodpi, KHÔNG phải bundle/APKS) của một trong các phiên bản được hỗ trợ:"
        & $Java -jar $Cli list-versions -p $Patches -b -f com.google.android.youtube
        exit 1
    }
    $Apk = $cand.FullName
}
if (-not $Out) {
    New-Item -ItemType Directory -Force "$Root\out" | Out-Null
    $Out = "$Root\out\" + [IO.Path]::GetFileNameWithoutExtension($Apk) + "-revanced.apk"
}

# Keystore riêng của bạn: tạo lần đầu, giữ lại để các bản sau cập nhật đè được nhau.
$Keystore = "$Root\keys\revanced.keystore"
New-Item -ItemType Directory -Force "$Root\keys" | Out-Null

$args = @("-jar", $Cli, "patch",
    "-p", $Patches, "-b",            # -b: rvp tự build, không có chữ ký PGP của ReVanced -> bỏ kiểm tra
    "-o", $Out,
    "-t", "$Root\tmp",
    "--keystore", $Keystore,
    "--keystore-entry-alias", "revanced",
    "--keystore-entry-password", "revanced",
    "--purge")
foreach ($e in $Enable)  { $args += @("-e", $e) }
foreach ($d in $Disable) { $args += @("-d", $d) }
if ($Force)     { $args += "-f" }
if ($Exclusive) { $args += "--exclusive" }
if ($Install) { $args += "-i" }
$args += $Apk

Write-Host "java $($args -join ' ')" -ForegroundColor DarkGray
# CLI ghi log ra stderr; PowerShell 5.1 với ErrorActionPreference=Stop sẽ dừng ngay dòng đầu -> tạm tắt.
$ErrorActionPreference = "Continue"
& $Java @args 2>&1 | ForEach-Object { "$_" }
$ErrorActionPreference = "Stop"
if ($LASTEXITCODE -ne 0) { throw "Patch thất bại (exit $LASTEXITCODE)" }
Write-Host "OK -> $Out" -ForegroundColor Green
Write-Host "Nhớ cài thêm GmsCore (MicroG) trước khi mở YouTube ReVanced: tools\app.revanced.android.gms-250932004-signed.apk"
