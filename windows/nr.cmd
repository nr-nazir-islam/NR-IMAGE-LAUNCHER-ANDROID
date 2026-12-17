@echo off
setlocal
if "%~3"=="" (
  echo Usage: nr.cmd BASE_URL DEVICE_ID DEVICE_TOKEN
  exit /b 2
)
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0nr-client.ps1" -BaseUrl "%~1" -DeviceId "%~2" -Token "%~3"
