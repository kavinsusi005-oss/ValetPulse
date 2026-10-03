@echo off
title ValetPulse Smart Parking System
color 4F

echo.
echo  ======================================================
echo   __   __     _      _   ____        _
echo   \ \ / /__ _| | ___| |_|  _ \ _   _| |___  ___
echo    \ V / _` | |/ _ \ __| |_) | | | | / __|/ _ \
echo     | | (_| | |  __/ |_|  __/| |_| | \__ \  __/
echo     |_|\__,_|_|\___|\__|_|    \__,_|_|___/\___|
echo.
echo       Smart Parking. Live Security.  v1.0
echo  ======================================================
echo.
echo  [1] Launching Driver Portal (Web UI) in browser...
start "" "%~dp0ValetPulse_App.html"
echo      Browser opened: ValetPulse_App.html
echo.
echo  [2] Starting Backend Console (Admin + Engine)...
echo  ======================================================
echo.

"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\bin\java.exe" -cp "%~dp0out" Main

echo.
echo  [ValetPulse] Session ended. Press any key to exit.
pause >nul
