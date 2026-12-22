@echo off
setlocal
cd /d "%~dp0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0setup.ps1"
if errorlevel 1 (
 echo Build failed. See the error above.
 pause
 exit /b 1
)
echo Ready: "%~dp0IPMonitor-1.6.2-Release.apk"
pause
