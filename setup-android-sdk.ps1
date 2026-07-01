# Setup Android SDK and build AAB
# Downloads minimal SDK components needed for building

$ErrorActionPreference = "Stop"
$projectRoot = $PSScriptRoot
$sdkRoot = "$projectRoot\sdk"

Write-Host "Setting up Android SDK..." -ForegroundColor Cyan

# Create SDK structure
$dirs = @("platforms", "build-tools", "platform-tools", "cmdline-tools")
foreach ($dir in $dirs) {
    $path = "$sdkRoot\$dir"
    if (-not (Test-Path $path)) {
        New-Item -ItemType Directory -Path $path -Force | Out-Null
    }
}

# Try to download SDK components using Gradle
Write-Host "Gradle will download required SDK components during build..." -ForegroundColor Yellow
Write-Host "This may take several minutes on first run." -ForegroundColor Yellow

# Update local.properties
$sdkPathEscaped = $sdkRoot -replace '\\', '\\'
Set-Content -Path "$projectRoot\local.properties" -Value "sdk.dir=$sdkPathEscaped" -Encoding UTF8

Write-Host "SDK path configured: $sdkRoot" -ForegroundColor Green

# Create keystore if missing
Write-Host "`nEnsuring keystore..." -ForegroundColor Cyan
& "$projectRoot\gradlew.bat" createKeystore --no-daemon -q
if ($LASTEXITCODE -ne 0) {
    Write-Host "Keystore creation failed" -ForegroundColor Red
    exit $LASTEXITCODE
}

# Build AAB - Gradle will download SDK components automatically
Write-Host "`nBuilding release AAB (version 1)..." -ForegroundColor Cyan
Write-Host "Gradle will download Android SDK components automatically..." -ForegroundColor Yellow
& "$projectRoot\gradlew.bat" bundleRelease --no-daemon

if ($LASTEXITCODE -eq 0) {
    $aabPath = "$projectRoot\app\build\outputs\bundle\release\app-release.aab"
    Write-Host "`nBUILD SUCCESSFUL" -ForegroundColor Green
    Write-Host "AAB: $aabPath" -ForegroundColor Green
} else {
    Write-Host "`nBuild failed. Check errors above." -ForegroundColor Red
    exit $LASTEXITCODE
}
