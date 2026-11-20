@echo off
chcp 65001 >nul
title 云枢智学 - 启动开发服务
node "%~dp0dev.mjs" start
echo.
pause
