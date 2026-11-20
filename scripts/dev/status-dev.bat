@echo off
chcp 65001 >nul
title 云枢智学 - 开发服务状态
node "%~dp0dev.mjs" status
echo.
pause
