@echo off
chcp 936 >nul
title NetMonitor Launcher

set JAVA_HOME=D:\Program Files\Android\Android Studio\jbr
set ANDROID_HOME=D:\JetBrains\Android\Sdk
set PATH=%ANDROID_HOME%\platform-tools;%ANDROID_HOME%\emulator;%PATH%

echo ============================================
echo   NetMonitor Launcher
echo   1. Build Android APK
echo   2. Launch emulator + install APK
echo   3. Forward ports + start app
echo   4. Run Desktop console
echo ============================================
echo.

REM === Step 1: Build APK ===
echo [1/4] Building Android APK...
call gradlew.bat :androidApp:assembleDebug
if %errorlevel% neq 0 (
    echo [FAILED] APK build failed
    pause
    exit /b 1
)
echo [OK] APK built successfully
echo.

REM === Step 2: Check / Start Emulator ===
echo [2/4] Checking emulator...

set AVD_NAME=Pixel_8

adb devices 2>nul | findstr /C:"emulator-" >nul
if %errorlevel% equ 0 (
    echo [OK] Emulator already running
) else (
    echo [INFO] Starting emulator %AVD_NAME%...
    start "Emulator" "%ANDROID_HOME%\emulator\emulator.exe" -avd %AVD_NAME% -no-snapshot -netdelay none -netspeed full
    
    echo [INFO] Waiting for emulator (up to 120s)...
    setlocal enabledelayedexpansion
    set WAIT_COUNT=0
    :wait_emu
    adb devices 2>nul | findstr /C:"emulator-" >nul
    if !errorlevel! equ 0 (
        echo [OK] Emulator detected
    ) else (
        set /a WAIT_COUNT+=1
        if !WAIT_COUNT! lss 60 (
            timeout /t 2 /nobreak >nul
            goto wait_emu
        ) else (
            endlocal
            echo [FAILED] Emulator start timeout
            pause
            exit /b 1
        )
    )
    endlocal
)

REM === Step 3: Wait for boot + install APK ===
echo [3/4] Waiting for system boot...
adb wait-for-device

:wait_boot
adb shell getprop sys.boot_completed 2>nul | findstr "1" >nul
if %errorlevel% neq 0 (
    timeout /t 2 /nobreak >nul
    goto wait_boot
)
echo [OK] System ready

echo Installing APK...
adb install -r androidApp\build\outputs\apk\debug\androidApp-debug.apk
if %errorlevel% neq 0 (
    echo [FAILED] APK install failed
    pause
    exit /b 1
)
echo [OK] APK installed
echo.

REM === Step 4: Forward ports + start app + run desktop ===
echo [4/4] Setting up connections...

adb forward tcp:9527 tcp:9527
adb forward tcp:8081 tcp:8081
adb shell am start -n com.kmp.netmonitor/.MainActivity

echo [OK] Port forwarding: 9527(desktop) 8081(web)
echo [OK] Android app launched
echo.

echo Launching Desktop console...
echo (Software rendering mode, first launch may take time)
start "NetMonitor-Desktop" cmd /c "cd /d %~dp0 && gradlew.bat :desktopApp:run && pause"

echo.
echo ============================================
echo   All done!
echo.
echo   Android: running on emulator
echo   Desktop: building/launching in new window
echo   Web:     http://127.0.0.1:8081/
echo.
echo   Desktop connection:
echo     IP: 127.0.0.1  Port: 9527
echo.
echo   Emulator web access:
echo     http://10.0.2.2:8081/
echo ============================================
echo.
pause
