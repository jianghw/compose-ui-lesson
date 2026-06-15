@echo off
REM Enable Git proxy for Clash/V2Ray etc.
REM Usage: proxy-on [port]  (default port: 7897)

set PROXY_PORT=7897
if not "%1"=="" set PROXY_PORT=%1

git config --global http.proxy http://127.0.0.1:%PROXY_PORT%
git config --global https.proxy http://127.0.0.1:%PROXY_PORT%

echo Git proxy enabled: http://127.0.0.1:%PROXY_PORT%
echo Run proxy-off to disable.
