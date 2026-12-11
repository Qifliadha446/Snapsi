<#
.SYNOPSIS
  Builds a signed Snapsi release and the files for a GitHub release (in-app updater, Snapsi 1.1.0+).

.DESCRIPTION
  1. Runs gradlew :app:assembleRelease (signed with the key from SnapsiKeys; this script never reads the key).
  2. Stops with a clear message when the APK is unsigned.
  3. Copies the APK to releases\Snapsi-<versionName>.apk.
  4. Writes releases\update.json (versionCode, versionName, apk, sha256, size, notesEn, notesId, minVersionCode)
     with the notes from releases\notes-en.txt and releases\notes-id.txt.
  5. Prints the gh command to publish. It does NOT run it.

  releases\ is git-ignored: nothing here is committed.

.EXAMPLE
  powershell -ExecutionPolicy Bypass -File tools\make-release.ps1
  powershell -ExecutionPolicy Bypass -File tools\make-release.ps1 -MinVersionCode 1 -SkipBuild
#>
param(
    # Installed versions below this cannot update in the app (they need a manual install).
    [int]$MinVersionCode = 1,
    # Use the APK already in app\build\outputs\apk\release (still checked for a signature).
    [switch]$SkipBuild
)

$ErrorActionPreference = 'Stop'

function Fail([string]$message) {
    Write-Host ""
    Write-Host "RELEASE STOPPED: $message" -ForegroundColor Red
    exit 1
}

$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$gradleFile = Join-Path $root 'app\build.gradle.kts'
$releases = Join-Path $root 'releases'
$apkDir = Join-Path $root 'app\build\outputs\apk\release'

# --- Version from app/build.gradle.kts ---------------------------------------------------------------
$gradleText = Get-Content -Raw -Encoding UTF8 $gradleFile
$codeMatch = [regex]::Match($gradleText, 'versionCode\s*=\s*(\d+)')
$nameMatch = [regex]::Match($gradleText, 'versionName\s*=\s*"([^"]+)"')
if (-not $codeMatch.Success -or -not $nameMatch.Success) { Fail "Could not read versionCode / versionName from app\build.gradle.kts." }
$versionCode = [int]$codeMatch.Groups[1].Value
$versionName = $nameMatch.Groups[1].Value
if ($versionName -notmatch '^[0-9A-Za-z][0-9A-Za-z.\-]{0,31}$') { Fail "versionName '$versionName' has characters that cannot be used in a release tag." }
Write-Host "Snapsi $versionName (versionCode $versionCode)" -ForegroundColor Cyan

# --- Release notes -------------------------------------------------------------------------------------
New-Item -ItemType Directory -Force $releases | Out-Null
$notesEnFile = Join-Path $releases 'notes-en.txt'
$notesIdFile = Join-Path $releases 'notes-id.txt'
foreach ($f in @($notesEnFile, $notesIdFile)) {
    if (-not (Test-Path $f)) { Fail "Missing $f. Write the release notes (a few short lines) in releases\notes-en.txt and releases\notes-id.txt first." }
}
$notesEn = (Get-Content -Raw -Encoding UTF8 $notesEnFile).Trim()
$notesId = (Get-Content -Raw -Encoding UTF8 $notesIdFile).Trim()
if ($notesEn.Length -eq 0 -or $notesId.Length -eq 0) { Fail "Release notes are empty (releases\notes-en.txt / releases\notes-id.txt)." }

# --- Java ----------------------------------------------------------------------------------------------
if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'lib\jvm.cfg'))) {
    foreach ($candidate in @('C:\Program Files\Android\Android Studio1\jbr', 'C:\Program Files\Android\Android Studio\jbr')) {
        if (Test-Path (Join-Path $candidate 'lib\jvm.cfg')) { $env:JAVA_HOME = $candidate; break }
    }
}
if (-not $env:JAVA_HOME) { Fail "JAVA_HOME is not set and Android Studio's JBR was not found." }

# --- Build ---------------------------------------------------------------------------------------------
if (-not $SkipBuild) {
    # Old outputs go first, so an unsigned build can never leave an older signed APK behind to be copied.
    if (Test-Path $apkDir) { Remove-Item -Recurse -Force $apkDir }
    Write-Host "Building the release APK (gradlew :app:assembleRelease)..."
    & (Join-Path $root 'gradlew.bat') ':app:assembleRelease'
    if ($LASTEXITCODE -ne 0) { Fail "gradlew :app:assembleRelease failed (exit code $LASTEXITCODE)." }
}

$signedApk = Join-Path $apkDir 'app-release.apk'
$unsignedApk = Join-Path $apkDir 'app-release-unsigned.apk'
if (-not (Test-Path $signedApk)) {
    if (Test-Path $unsignedApk) {
        Fail "The release build is UNSIGNED (app-release-unsigned.apk). The signing key was not found: check that SnapsiKeys\keystore.properties exists (see docs\RELEASE.md). An unsigned APK can never update Snapsi."
    }
    Fail "No release APK found in $apkDir."
}

# Second check: apksigner from the Android SDK must accept the signature.
$sdkDir = $null
$localProps = Join-Path $root 'local.properties'
if (Test-Path $localProps) {
    $line = Get-Content $localProps | Where-Object { $_ -match '^sdk\.dir=' } | Select-Object -First 1
    if ($line) { $sdkDir = ($line -replace '^sdk\.dir=', '') -replace '\\\\', '\' -replace '\\:', ':' }
}
if (-not $sdkDir -and $env:ANDROID_HOME) { $sdkDir = $env:ANDROID_HOME }
$apksigner = $null
if ($sdkDir -and (Test-Path (Join-Path $sdkDir 'build-tools'))) {
    $apksigner = Get-ChildItem (Join-Path $sdkDir 'build-tools') -Directory | Sort-Object Name -Descending |
        ForEach-Object { Join-Path $_.FullName 'apksigner.bat' } | Where-Object { Test-Path $_ } | Select-Object -First 1
}
if ($apksigner) {
    & $apksigner verify $signedApk | Out-Null
    if ($LASTEXITCODE -ne 0) { Fail "apksigner says the APK is not properly signed. Do not publish it." }
    Write-Host "Signature: OK (apksigner verify)" -ForegroundColor Green
} else {
    Write-Host "Warning: apksigner not found in the Android SDK; only the file name was checked." -ForegroundColor Yellow
}

# The APK must be the version we read above.
$metadata = Join-Path $apkDir 'output-metadata.json'
if (Test-Path $metadata) {
    $meta = Get-Content -Raw -Encoding UTF8 $metadata | ConvertFrom-Json
    $built = $meta.elements | Select-Object -First 1
    if ($built -and ([int]$built.versionCode -ne $versionCode -or $built.versionName -ne $versionName)) {
        Fail "The built APK is $($built.versionName) ($($built.versionCode)), not $versionName ($versionCode). Build again."
    }
}

# --- Copy, checksum, update.json -------------------------------------------------------------------------
$apkName = "Snapsi-$versionName.apk"
$outApk = Join-Path $releases $apkName
Copy-Item -Force $signedApk $outApk
$sha256 = (Get-FileHash -Algorithm SHA256 $outApk).Hash.ToLowerInvariant()
$size = (Get-Item $outApk).Length

$update = [ordered]@{
    versionCode    = $versionCode
    versionName    = $versionName
    apk            = $apkName
    sha256         = $sha256
    size           = $size
    notesEn        = $notesEn
    notesId        = $notesId
    minVersionCode = $MinVersionCode
}
$json = $update | ConvertTo-Json -Depth 3
$updateFile = Join-Path $releases 'update.json'
# UTF-8 without BOM (Windows PowerShell's default would add one).
[System.IO.File]::WriteAllText($updateFile, $json, (New-Object System.Text.UTF8Encoding($false)))

Write-Host ""
Write-Host "Done:" -ForegroundColor Green
Write-Host "  $outApk"
Write-Host "  $updateFile"
Write-Host "  size   $size bytes"
Write-Host "  sha256 $sha256"
Write-Host ""
Write-Host "Publish (check the APK on a tablet first). Do NOT mark it as draft or pre-release, or the app won't see it:" -ForegroundColor Cyan
Write-Host "  gh release create v$versionName releases/$apkName releases/update.json --title `"Snapsi $versionName`" --notes-file releases/notes-en.txt"
