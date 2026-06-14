@echo off
chcp 936 >nul
title NetMonitor Launcher - Web Mode

set JAVA_HOME=D:\Program Files\Android\Android Studio\jbr
set ANDROID_HOME=D:\JetBrains\Android\Sdk
set PATH=%ANDROID_HOME%\platform-tools;%ANDROID_HOME%\emulator;%PATH%
set AVD_NAME=Pixel_8

echo ============================================
echo   NetMonitor Launcher (Web Mode)
echo   1. Build APK
echo   2. Start emulator (if needed)
echo   3. Install + run app
echo   4. Open Web UI in browser
echo ============================================
echo.

REM Step 1: Build
echo [1/4] Building APK...
call gradlew.bat :androidApp:assembleDebug
if %errorlevel% neq 0 (
    echo [FAILED] Build error
    pause
    exit /b 1
)
echo [OK] APK built
echo.

REM Step 2: Check/Start emulator
echo [2/4] Checking emulator...
adb devices 2>nul | findstr /C:"emulator-" >nul
if %errorlevel% neq 0 (
    echo [INFO] Starting emulator: %AVD_NAME%
    start "Emulator" "%ANDROID_HOME%\emulator\emulator.exe" -avd %AVD_NAME% -no-snapshot
    echo Waiting for device (up to 120s)...
    adb wait-for-device
    :wait_boot
    adb shell getprop sys.boot_completed 2>nul | findstr "1" >nul
    if %errorlevel% neq 0 (
        timeout /t 3 /nobreak >nul
        goto wait_boot
    )
)
echo [OK] Emulator ready
echo.

REM Step 3: Install + forward + launch
echo [3/4] Installing APK...
adb install -r androidApp\build\outputs\apk\debug\androidApp-debug.apk
adb forward tcp:9527 tcp:9527
adb forward tcp:8081 tcp:8081
adb shell am start -n com.kmp.netmonitor/.MainActivity
echo [OK] App launched
echo.

REM Step 4: Open web browser
echo [4/4] Opening Web UI...
start http://127.0.0.1:8081/
echo.

echo ============================================
echo   All ready!
echo.
echo   Web UI:  http://127.0.0.1:8081/
echo   API:     http://127.0.0.1:8081/api/status
echo.
echo   Desktop app (requires GPU):
echo     gradlew :desktopApp:run
echo.
echo   USB forwarding is already set.
echo ============================================
echo.
pause
