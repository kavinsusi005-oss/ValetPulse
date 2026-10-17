@echo off
title ValetPulse Mobile Cloud Server
echo ========================================================
echo   ValetPulse Mobile Cloud Server & API Gateway
echo ========================================================
echo.
echo Starting ValetPulse Mobile Gateway on port 8080...
echo.
"C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\bin\java.exe" -cp out MainServer 8080
pause
