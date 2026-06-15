@echo off
REM 启用 Git 代理（使用 Clash/V2Ray 等代理工具时运行）
REM 默认端口 7897，可修改为你的代理端口

set PROXY_PORT=7897
if not "%1"=="" set PROXY_PORT=%1

git config --global http.proxy http://127.0.0.1:%PROXY_PORT%
git config --global https.proxy http://127.0.0.1:%PROXY_PORT%

echo Git 代理已启用: http://127.0.0.1:%PROXY_PORT%
echo 运行 proxy-off.bat 可关闭代理
