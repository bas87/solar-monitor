@echo off
setlocal enabledelayedexpansion

echo ============================================
echo Solar Monitor APK Builder
echo ============================================
echo.

set "PROJECT_DIR=%~dp0"
set "SDK_DIR=%PROJECT_DIR%android-sdk"
set "CMDLINE_TOOLS_URL=https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip"
set "CMDLINE_TOOLS_ZIP=%PROJECT_DIR%cmdline-tools.zip"

:: Check for Java
java -version >nul 2>&1
if errorlevel 1 (
    echo ERROR: Java is not installed or not in PATH
    echo Please install Java JDK 17 or newer
    pause
    exit /b 1
)
echo [OK] Java found

:: Check if SDK already exists
if exist "%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat" (
    echo [OK] Android SDK already set up
    goto :accept_licenses
)

:: Download Android command-line tools
echo.
echo Downloading Android command-line tools...
if not exist "%CMDLINE_TOOLS_ZIP%" (
    curl -L -o "%CMDLINE_TOOLS_ZIP%" "%CMDLINE_TOOLS_URL%"
    if errorlevel 1 (
        echo ERROR: Failed to download command-line tools
        pause
        exit /b 1
    )
)
echo [OK] Downloaded

:: Extract command-line tools
echo.
echo Extracting command-line tools...
if not exist "%SDK_DIR%" mkdir "%SDK_DIR%"
if not exist "%SDK_DIR%\cmdline-tools" mkdir "%SDK_DIR%\cmdline-tools"

:: Use PowerShell to extract
powershell -Command "Expand-Archive -Force '%CMDLINE_TOOLS_ZIP%' '%SDK_DIR%\cmdline-tools'"
if errorlevel 1 (
    echo ERROR: Failed to extract command-line tools
    pause
    exit /b 1
)

:: Rename to 'latest' as required by sdkmanager
if exist "%SDK_DIR%\cmdline-tools\cmdline-tools" (
    move "%SDK_DIR%\cmdline-tools\cmdline-tools" "%SDK_DIR%\cmdline-tools\latest" >nul
)
echo [OK] Extracted

:accept_licenses
:: Set environment for this session
set "ANDROID_HOME=%SDK_DIR%"
set "ANDROID_SDK_ROOT=%SDK_DIR%"
set "PATH=%SDK_DIR%\cmdline-tools\latest\bin;%SDK_DIR%\platform-tools;%PATH%"

:: Accept licenses
echo.
echo Accepting Android SDK licenses...
echo y | call "%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat" --licenses >nul 2>&1

:: Install required SDK components
echo.
echo Installing Android SDK components (this may take a few minutes)...
call "%SDK_DIR%\cmdline-tools\latest\bin\sdkmanager.bat" "platforms;android-34" "build-tools;34.0.0"
if errorlevel 1 (
    echo ERROR: Failed to install SDK components
    pause
    exit /b 1
)
echo [OK] SDK components installed

:: Create local.properties
echo.
echo Creating local.properties...
echo sdk.dir=%SDK_DIR:\=\\%> "%PROJECT_DIR%local.properties"
echo [OK] local.properties created

:: Build the APK
echo.
echo ============================================
echo Building APK...
echo ============================================
echo.

cd /d "%PROJECT_DIR%"
call "%PROJECT_DIR%gradlew.bat" assembleDebug

if errorlevel 1 (
    echo.
    echo ERROR: Build failed
    pause
    exit /b 1
)

echo.
echo ============================================
echo BUILD SUCCESSFUL!
echo ============================================
echo.
echo APK location:
echo %PROJECT_DIR%app\build\outputs\apk\debug\app-debug.apk
echo.
echo Copy this APK to USB drive and install on your TV via file manager.
echo.
pause
