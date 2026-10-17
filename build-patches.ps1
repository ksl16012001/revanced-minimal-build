# Build ReVanced Patches (.rvp) từ source GitLab, offline (không cần GitHub Packages token).
# Yêu cầu: JDK 17 tại C:\Program Files\Java\jdk-17, Android SDK tại tools\android-sdk,
# và các artifact đã cài trong %USERPROFILE%\.m2 (xem README.md mục "Vì sao build offline được").
param(
    [string]$Branch = "local/fixes"   # nhánh local = origin/dev + patch "Fix oversized saved state" + build offline; "dev"/"main" = upstream
)
$ErrorActionPreference = "Stop"
$Root = $PSScriptRoot
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:GRADLE_USER_HOME = "$Root\.gradle-home"
$env:ANDROID_HOME = "$Root\tools\android-sdk"
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

Push-Location "$Root\src"
try {
    git fetch --quiet origin
    git checkout --quiet $Branch
    if ($Branch -eq "local/fixes") { git rebase --quiet origin/dev } else { git merge --quiet --ff-only "origin/$Branch" }
    if ($LASTEXITCODE -ne 0) { throw "Cập nhật nhánh $Branch thất bại (xung đột rebase?)" }
    # settings.gradle.kts đã được sửa để dùng mavenLocal (xem README). Nếu upstream ghi đè, chạy lại patch:
    if (-not (Select-String -Path settings.gradle.kts -Pattern "mavenLocal" -Quiet)) {
        Write-Host "settings.gradle.kts chưa có mavenLocal -> áp lại bản vá offline" -ForegroundColor Yellow
        & python -I "$Root\tools\patch-settings.py" settings.gradle.kts
    }
    # dùng dấu / vì file .properties coi \ là ký tự escape (\r -> xuống dòng)
    "sdk.dir=" + ($env:ANDROID_HOME -replace '\\','/') | Set-Content -Encoding ascii local.properties

    .\gradlew.bat :patches:buildAndroid --no-daemon
    if ($LASTEXITCODE -ne 0) { throw "Gradle build thất bại (exit $LASTEXITCODE)" }

    $rvp = Get-ChildItem patches\build\libs\patches-*.rvp | Where-Object { $_.Name -notmatch 'sources|javadoc' } | Sort-Object LastWriteTime -Descending | Select-Object -First 1
    New-Item -ItemType Directory -Force "$Root\out" | Out-Null
    Copy-Item $rvp.FullName "$Root\out\patches.rvp" -Force
    Write-Host "OK -> $Root\out\patches.rvp  (từ $($rvp.Name))" -ForegroundColor Green
}
finally { Pop-Location }
