# Final script to create AAB - handles everything

$ErrorActionPreference = "Continue"
$projectRoot = $PSScriptRoot
$sdkRoot = "$projectRoot\sdk"
$env:ANDROID_HOME = $sdkRoot

Write-Host "========================================" -ForegroundColor Cyan
Write-Host "  Creating Release AAB (Version 1)" -ForegroundColor Cyan
Write-Host "========================================" -ForegroundColor Cyan
Write-Host ""

# Step 1: Ensure SDK structure
Write-Host "[1/4] Setting up SDK structure..." -ForegroundColor Yellow
$dirs = @("platforms", "build-tools", "platform-tools", "cmdline-tools\latest")
foreach ($dir in $dirs) {
    $path = "$sdkRoot\$dir"
    if (-not (Test-Path $path)) {
        New-Item -ItemType Directory -Path $path -Force | Out-Null
    }
}

# Step 2: Install SDK components if missing
$platform36 = Test-Path "$sdkRoot\platforms\android-36"
$buildTools = Test-Path "$sdkRoot\build-tools\34.0.0"
$platformTools = Test-Path "$sdkRoot\platform-tools\adb.exe"

if (-not $platform36 -or -not $buildTools -or -not $platformTools) {
    Write-Host "[2/4] Installing SDK components (this will take 5-15 minutes)..." -ForegroundColor Yellow
    Write-Host "      Please wait, downloading Platform 36, Build Tools, and Platform Tools..." -ForegroundColor Gray
    
    $sdkmanager = "$sdkRoot\cmdline-tools\latest\bin\sdkmanager.bat"
    if (-not (Test-Path $sdkmanager)) {
        Write-Host "ERROR: SDK manager not found. Please ensure SDK command-line tools are installed." -ForegroundColor Red
        exit 1
    }
    
    # Accept licenses
    Write-Host "      Accepting licenses..." -ForegroundColor Gray
    echo "y" | & $sdkmanager --sdk_root=$sdkRoot --licenses 2>&1 | Out-Null
    
    # Install components one by one
    $components = @(
        @{Name="Platform 36"; Package="platforms;android-36"},
        @{Name="Build Tools 34.0.0"; Package="build-tools;34.0.0"},
        @{Name="Platform Tools"; Package="platform-tools"}
    )
    
    foreach ($comp in $components) {
        Write-Host "      Installing $($comp.Name)..." -ForegroundColor Gray
        echo "y" | & $sdkmanager --sdk_root=$sdkRoot $comp.Package 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) {
            Write-Host "      Warning: Installation of $($comp.Name) may have failed" -ForegroundColor Yellow
        }
    }
    
    Write-Host "      SDK installation completed" -ForegroundColor Green
} else {
    Write-Host "[2/4] SDK components already installed" -ForegroundColor Green
}

# Step 3: Configure build
Write-Host "[3/4] Configuring build..." -ForegroundColor Yellow
$sdkPathEscaped = $sdkRoot -replace '\\', '\\'
Set-Content -Path "$projectRoot\local.properties" -Value "sdk.dir=$sdkPathEscaped" -Encoding UTF8

# Ensure keystore
Write-Host "      Ensuring keystore..." -ForegroundColor Gray
& "$projectRoot\gradlew.bat" createKeystore --no-daemon -q 2>&1 | Out-Null

# Step 4: Build AAB
Write-Host "[4/4] Building release AAB..." -ForegroundColor Yellow
Write-Host ""

& "$projectRoot\gradlew.bat" bundleRelease --no-daemon

if ($LASTEXITCODE -eq 0) {
    $aabPath = "$projectRoot\app\build\outputs\bundle\release\app-release.aab"
    if (Test-Path $aabPath) {
        $file = Get-Item $aabPath
        Write-Host ""
        Write-Host "========================================" -ForegroundColor Green
        Write-Host "  BUILD SUCCESSFUL!" -ForegroundColor Green
        Write-Host "========================================" -ForegroundColor Green
        Write-Host ""
        Write-Host "AAB File: $aabPath" -ForegroundColor Green
        Write-Host "Size: $([math]::Round($file.Length / 1MB, 2)) MB" -ForegroundColor Green
        Write-Host "Version: 1.0 (versionCode: 1)" -ForegroundColor Green
        Write-Host "Package: com.protex.b.dns" -ForegroundColor Green
        Write-Host ""
    } else {
        Write-Host "Build completed but AAB not found at expected location." -ForegroundColor Yellow
    }
} else {
    Write-Host ""
    Write-Host "Build failed. Please check the errors above." -ForegroundColor Red
    exit $LASTEXITCODE
}
