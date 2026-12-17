@echo off
setlocal
set "DEFAULT_BASE_URL=https://nr-image-launcher-android.vercel.app"

if "%~2"=="" (
  echo Usage: nr.cmd DEVICE_ID DEVICE_TOKEN
  echo Optional: nr.cmd BASE_URL DEVICE_ID DEVICE_TOKEN
  exit /b 2
)

if "%~3"=="" (
  set "BASE_URL=%DEFAULT_BASE_URL%"
  set "DEVICE_ID=%~1"
  set "DEVICE_TOKEN=%~2"
) else (
  set "BASE_URL=%~1"
  set "DEVICE_ID=%~2"
  set "DEVICE_TOKEN=%~3"
)

powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0nr-client.ps1" -BaseUrl "%BASE_URL%" -DeviceId "%DEVICE_ID%" -Token "%DEVICE_TOKEN%"
