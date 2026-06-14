@echo off
chcp 936 >nul
title NetMonitor Build APK

set JAVA_HOME=D:\Program Files\Android\Android Studio\jbr
set ANDROID_HOME=D:\JetBrains\Android\Sdk

call gradlew.bat :androidApp:assembleDebug
if %errorlevel% equ 0 (
    echo.
    echo Build success!
    echo APK: androidApp\build\outputs\apk\debug\androidApp-debug.apk
) else (
    echo Build failed!
)
pause
