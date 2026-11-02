@echo off
cd /d "%~dp0"
title ValetPulse Captain Console
color 1F

echo ======================================================
echo   ValetPulse Captain Console (Admin & Security)
echo ======================================================
echo.

where java >nul 2>&1
if %ERRORLEVEL% EQU 0 (
    java -jar "%~dp0ValetPulse_Captain.jar"
    goto done
)

if exist "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\bin\java.exe" (
    "C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\bin\java.exe" -jar "%~dp0ValetPulse_Captain.jar"
    goto done
)

echo [!] Java was not found on your system.
echo Please install Java 17+ or OpenJDK from https://adoptium.net/
pause

:done
