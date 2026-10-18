@echo off
title ValetPulse Public Cloud Tunnel
color 2F

echo ================================================================
echo   ValetPulse Public Cloud Tunnel (Free Global Access)
echo ================================================================
echo.
echo Starting secure public HTTPS tunnel for port 8080...
echo.
echo Once connected, look for the 'https://xxxx.lhr.life' link below!
echo Open that HTTPS link in your mobile browser (or scan QR code).
echo ================================================================
echo.

ssh -R 80:localhost:8080 nokey@localhost.run

pause
