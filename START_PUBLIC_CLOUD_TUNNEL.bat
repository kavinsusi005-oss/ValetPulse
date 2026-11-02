@echo off
cd /d "%~dp0"
title ValetPulse Public Cloud Tunnel
color 2F

echo ================================================================
echo   ValetPulse Public Cloud Tunnel (Free Global Access)
echo ================================================================
echo.
echo Starting secure public HTTPS tunnel for port 8080 via Port 443...
echo.
echo Once connected, look for your public link:
echo 'https://xxxx.run.pinggy-free.link'
echo.
echo Open that link on your phone (tap 'Enter site' to view ValetPulse).
echo ================================================================
echo.

ssh -o StrictHostKeyChecking=accept-new -o ServerAliveInterval=30 -p 443 -R0:localhost:8080 a.pinggy.io

pause
