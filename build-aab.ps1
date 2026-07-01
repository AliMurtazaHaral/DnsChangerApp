# Build AAB - checks SDK and builds

$ErrorActionPreference = "Stop"
$projectRoot = $PSScriptRoot
$sdkRoot = "$projectRoot\sdk"
$env:ANDROID_HOME = $sdkRoot

Write-Host "=== Building Release AAB (Version 1) ===" -ForegroundColor Cyan
Write-Host ""

# Check if SDK components are installed
$platform36 = Test-Path "$sdkRoot\platforms\android-36"
$buildTools = Test-Path "$sdkRoot\build-tools\34.0.0"
$platformTools = Test-Path "$sdkRoot\platform-tools\adb.exe"

if (-not $platform36 -or -not $buildTools -or -not $platformTools) {
    Write-Host "SDK components not fully installed yet." -ForegroundColor Yellow
    Write-Host "Installing required components..." -ForegroundColor Yellow
    
    $sdkmanager = "$sdkRoot\cmdline-tools\latest\bin\sdkmanager.bat"
    if (-not (Test-Path $sdkmanager)) {
        Write-Host "SDK manager not found. Please run install-sdk-and-build.ps1 first." -ForegroundColor Red
        exit 1
    }
    
    # Accept licenses
    echo "y" | & $sdkmanager --sdk_root=$sdkRoot --licenses 2>&1 | Out-Null
    
    # Install components
    Write-Host "Installing Platform 36, Build Tools, Platform Tools..." -ForegroundColor Cyan
    & $sdkmanager --sdk_root=$sdkRoot "platforms;android-36" "build-tools;34.0.0" "platform-tools" 2>&1 | Out-Null
    
    if ($LASTEXITCODE -ne 0) {
        Write-Host "SDK installation failed. Please check your internet connection." -ForegroundColor Red
        exit 1
    }
}

# Configure local.properties
$sdkPathEscaped = $sdkRoot -replace '\\', '\\'
Set-Content -Path "$projectRoot\local.properties" -Value "sdk.dir=$sdkPathEscaped" -Encoding UTF8

# Ensure keystore exists
Write-Host "Checking keystore..." -ForegroundColor Gray
& "$projectRoot\gradlew.bat" createKeystore --no-daemon -q 2>&1 | Out-Null

# Build AAB
Write-Host ""
Write-Host "Building release AAB..." -ForegroundColor Cyan
& "$projectRoot\gradlew.bat" bundleRelease --no-daemon

if ($LASTEXITCODE -eq 0) {
    $aabPath = "$projectRoot\app\build\outputs\bundle\release\app-release.aab"
    if (Test-Path $aabPath) {
        $file = Get-Item $aabPath
        Write-Host ""
        Write-Host "========================================" -ForegroundColor Green
        Write-Host "BUILD SUCCESSFUL!" -ForegroundColor Green
        Write-Host "========================================" -ForegroundColor Green
        Write-Host "AAB Location: $aabPath" -ForegroundColor Green
        Write-Host "File Size: $([math]::Round($file.Length / 1MB, 2)) MB" -ForegroundColor Green
        Write-Host "Version: 1.0 (versionCode: 1)" -ForegroundColor Green
        Write-Host ""
    } else {
        Write-Host "Build completed but AAB file not found at expected location." -ForegroundColor Yellow
    }
} else {
    Write-Host ""
    Write-Host "Build failed. Check errors above." -ForegroundColor Red
    exit $LASTEXITCODE
}
