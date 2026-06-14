@echo off
chcp 65001 >nul
title NetMonitor 一键启动脚本

echo ============================================
echo   NetMonitor 一键启动（Android + 桌面端）
echo ============================================
echo.

:: 设置 Java 和 Android SDK 路径
set JAVA_HOME=D:\Program Files\Android\Android Studio\jbr
set ANDROID_HOME=D:\JetBrains\Android\Sdk
set ANDROID_SDK_ROOT=
set PATH=%ANDROID_HOME%\platform-tools;%ANDROID_HOME%\emulator;%PATH%

:: 1. 编译 Android APK
echo [1/6] 编译 Android APK ...
call gradlew.bat :androidApp:assembleDebug
if %errorlevel% neq 0 (
    echo ❌ APK 编译失败，请检查错误信息
    pause
    exit /b 1
)
echo ✅ APK 编译成功
echo.

:: 2. 查找并启动模拟器
echo [2/6] 检查模拟器状态 ...
set AVD_NAME=Pixel_8
set EMULATOR_CMD=%ANDROID_HOME%\emulator\emulator.exe

:: 检查是否有运行中的模拟器
adb devices | findstr /C:"emulator-5554" >nul
if %errorlevel% equ 0 (
    echo ✅ 模拟器已在运行
    set DEVICE=emulator-5554
) else (
    echo ⏳ 启动模拟器 %AVD_NAME% ...
    start "NetMonitor Emulator" "%EMULATOR_CMD%" -avd %AVD_NAME% -no-snapshot -netdelay none -netspeed full
    echo 等待模拟器启动（最多 120 秒）...
    
    setlocal enabledelayedexpansion
    set TIMEOUT=120
    set COUNTER=0
    :wait_emulator
    adb devices | findstr /C:"emulator-" >nul
    if !errorlevel! equ 0 (
        echo ✅ 模拟器已连接
    ) else (
        set /a COUNTER+=1
        if !COUNTER! lss !TIMEOUT! (
            timeout /t 2 /nobreak >nul
            goto wait_emulator
        ) else (
            echo ❌ 模拟器启动超时，请手动启动
            pause
            exit /b 1
        )
    )
    set DEVICE=emulator-5554
    endlocal
)

:: 3. 等待系统就绪
echo [3/6] 等待 Android 系统启动完成 ...
adb -s %DEVICE% wait-for-device
:wait_boot
adb -s %DEVICE% shell getprop sys.boot_completed 2>nul | findstr "1" >nul
if %errorlevel% neq 0 (
    timeout /t 2 /nobreak >nul
    goto wait_boot
)
echo ✅ 系统已就绪
echo.

:: 4. 安装 APK
echo [4/6] 安装 APK 到模拟器 ...
adb -s %DEVICE% install -r androidApp\build\outputs\apk\debug\androidApp-debug.apk
if %errorlevel% neq 0 (
    echo ❌ APK 安装失败
    pause
    exit /b 1
)
echo ✅ APK 安装成功
echo.

:: 5. 设置端口转发 + 启动 App
echo [5/6] 设置端口转发并启动应用 ...
adb -s %DEVICE% forward tcp:9527 tcp:9527
adb -s %DEVICE% forward tcp:8081 tcp:8081
adb -s %DEVICE% shell am start -n com.kmp.netmonitor/.MainActivity
echo ✅ 端口转发: 9527(桌面端) 8081(Web端)
echo ✅ Android 应用已启动
echo.

:: 6. 编译并启动桌面端
echo [6/6] 编译并启动桌面端控制台 ...
echo ⚠ 桌面端使用软件渲染（当前环境不支持 DirectX12）
echo ⚠ 第一次启动需要下载依赖，请耐心等待
echo.
start "NetMonitor Desktop" cmd /c "cd /d %~dp0 && set JAVA_HOME=%JAVA_HOME% && set ANDROID_HOME=%ANDROID_HOME% && set ANDROID_SDK_ROOT= && gradlew.bat :desktopApp:run && pause"

echo.
echo ============================================
echo   ✅ 全部启动完成！
echo.
echo   📱 Android: 模拟器中正在运行
echo   🖥️ 桌面端: 正在编译启动（新窗口）
echo   🌐 Web 端: http://127.0.0.1:8081/
echo.
echo   桌面端连接信息：
echo     IP: 127.0.0.1（USB/ADB 模式）
echo     端口: 9527
echo.
echo   快速连接模拟器 Web：
echo   模拟器浏览器打开 http://10.0.2.2:8081/
echo.
echo   关闭脚本不会关闭窗口，请分别关闭
echo ============================================
echo.
pause
