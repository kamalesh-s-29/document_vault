@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0setup-jwt-secret.ps1"
pause
