@echo off
REM 关闭 Git 代理

git config --global --unset http.proxy 2>nul
git config --global --unset https.proxy 2>nul

echo Git 代理已关闭
