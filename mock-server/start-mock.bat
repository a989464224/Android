@echo off
cd /d "%~dp0"

REM 1) Start the mock server in its own window (ignore EADDRINUSE if already running)
start "SealTalk Mock Server" cmd /k "node server.js"

REM 2) Wait a moment for the server to come up
timeout /t 2 /nobreak >nul

REM 3) Set up adb reverse. NOTE: this must be re-run every time the phone is reconnected.
set ADB=C:\Users\31485\AppData\Local\Android\Sdk\platform-tools\adb.exe
"%ADB%" reverse tcp:8080 tcp:8080
echo.
echo --- adb reverse list ---
"%ADB%" reverse --list

echo.
echo If you see "tcp:8080 tcp:8080" above, it is ready.
echo Open the app and click "get verification code" now.
pause
