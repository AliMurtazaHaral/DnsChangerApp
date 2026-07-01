# Complete setup: Download SDK, install components, build AAB

$ErrorActionPreference = "Stop"
$projectRoot = $PSScriptRoot
$sdkRoot = "$projectRoot\sdk"
$env:ANDROID_HOME = $sdkRoot

Write-Host "=== Android SDK Setup and AAB Build ===" -ForegroundColor Cyan
Write-Host ""

# Step 1: Create SDK structure
Write-Host "[1/5] Creating SDK structure..." -ForegroundColor Yellow
$dirs = @("platforms", "build-tools", "platform-tools", "cmdline-tools\latest")
foreach ($dir in $dirs) {
    $path = "$sdkRoot\$dir"
    if (-not (Test-Path $path)) {
        New-Item -ItemType Directory -Path $path -Force | Out-Null
    }
}

# Step 2: Download SDK command-line tools if missing
$sdkmanager = "$sdkRoot\cmdline-tools\latest\bin\sdkmanager.bat"
if (-not (Test-Path $sdkmanager)) {
    Write-Host "[2/5] Downloading SDK command-line tools (this may take a few minutes)..." -ForegroundColor Yellow
    $toolsDir = "$sdkRoot\cmdline-tools\latest"
    $url = "https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
    $zip = "$sdkRoot\tools.zip"
    
    try {
        [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
        (New-Object System.Net.WebClient).DownloadFile($url, $zip)
        Expand-Archive -Path $zip -DestinationPath "$sdkRoot\temp" -Force
        Move-Item -Path "$sdkRoot\temp\cmdline-tools\*" -Destination $toolsDir -Force -ErrorAction SilentlyContinue
        Remove-Item -Path "$sdkRoot\temp" -Recurse -Force -ErrorAction SilentlyContinue
        Remove-Item -Path $zip -Force -ErrorAction SilentlyContinue
        Write-Host "SDK tools downloaded" -ForegroundColor Green
    } catch {
        Write-Host "Download failed: $_" -ForegroundColor Red
        exit 1
    }
} else {
    Write-Host "[2/5] SDK tools already present" -ForegroundColor Green
}

# Step 3: Accept licenses
Write-Host "[3/5] Accepting SDK licenses..." -ForegroundColor Yellow
& $sdkmanager --sdk_root=$sdkRoot --licenses --accept 2>&1 | Out-Null

# Step 4: Install required SDK components
Write-Host "[4/5] Installing SDK components (Platform 36, Build Tools, Platform Tools)..." -ForegroundColor Yellow
Write-Host "This may take 5-10 minutes depending on your internet speed..." -ForegroundColor Gray

$components = @("platforms;android-36", "build-tools;34.0.0", "platform-tools")
foreach ($component in $components) {
    Write-Host "  Installing $component..." -ForegroundColor Gray
    & $sdkmanager --sdk_root=$sdkRoot $component 2>&1 | Out-Null
    if ($LASTEXITCODE -ne 0) {
        Write-Host "Failed to install $component" -ForegroundColor Red
        exit 1
    }
}

Write-Host "SDK components installed" -ForegroundColor Green

# Step 5: Configure local.properties
Write-Host "[5/5] Configuring build..." -ForegroundColor Yellow
$sdkPathEscaped = $sdkRoot -replace '\\', '\\'
Set-Content -Path "$projectRoot\local.properties" -Value "sdk.dir=$sdkPathEscaped" -Encoding UTF8

# Create keystore if missing
Write-Host "Ensuring keystore..." -ForegroundColor Gray
& "$projectRoot\gradlew.bat" createKeystore --no-daemon -q 2>&1 | Out-Null

# Build AAB
Write-Host ""
Write-Host "=== Building Release AAB (Version 1) ===" -ForegroundColor Cyan
& "$projectRoot\gradlew.bat" bundleRelease --no-daemon

if ($LASTEXITCODE -eq 0) {
    $aabPath = "$projectRoot\app\build\outputs\bundle\release\app-release.aab"
    Write-Host ""
    Write-Host "========================================" -ForegroundColor Green
    Write-Host "BUILD SUCCESSFUL!" -ForegroundColor Green
    Write-Host "========================================" -ForegroundColor Green
    Write-Host "AAB Location: $aabPath" -ForegroundColor Green
    Write-Host "Version: 1.0 (versionCode: 1)" -ForegroundColor Green
    Write-Host ""
} else {
    Write-Host ""
    Write-Host "Build failed. Check errors above." -ForegroundColor Red
    exit $LASTEXITCODE
}
