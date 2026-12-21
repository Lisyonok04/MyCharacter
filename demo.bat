@echo off
setlocal
powershell.exe -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%~dp0security\launch.ps1" demo
if errorlevel 1 (
    pause
    exit /b 1
)
pause
