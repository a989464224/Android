@echo off
cd /d "%~dp0"
setlocal EnableDelayedExpansion

set "ADB=C:\Users\31485\AppData\Local\Android\Sdk\platform-tools\adb.exe"
set "PORT=8081"

echo ==================================================
echo   SealTalk Mock Server Launcher
echo ==================================================
echo.

REM ---- 0) node available? ----
where node >nul 2>&1
if errorlevel 1 (
    echo [ERROR] node not found in PATH. Install Node.js first.
    goto :end
)

REM ---- 1) kill whatever is holding the port ----
echo [1/4] Checking port %PORT% ...
set "OLDPID="
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":%PORT% " ^| findstr "LISTENING"') do set "OLDPID=%%a"
if defined OLDPID (
    echo       Killing old process PID=!OLDPID! ...
    taskkill /PID !OLDPID! /F >nul 2>&1
    ping -n 2 127.0.0.1 >nul
    echo       Old process stopped.
) else (
    echo       Port %PORT% is free.
)

REM ---- 2) start server in its own window ----
echo [2/4] Starting mock server ...
start "SealTalk Mock Server" cmd /k "node server.js"
ping -n 3 127.0.0.1 >nul

REM ---- 3) health check ----
echo [3/4] Health check ...
set "CODE="
for /f %%a in ('curl -s -m 5 -o nul -w "%%{http_code}" http://127.0.0.1:%PORT%/user/find/86/13800138000 2^>nul') do set "CODE=%%a"
if "!CODE!"=="200" (
    echo       Server is UP  ^(HTTP 200^).
) else (
    echo       [WARN] No HTTP 200 from server ^(code=!CODE!^). Check the server window.
)

REM ---- 4) adb reverse on EVERY connected device ----
echo [4/4] Setting adb reverse on all connected devices ...
set "N=0"
for /f "skip=1 tokens=1" %%d in ('%ADB% devices') do (
    if /i not "%%d"=="List" (
        %ADB% -s %%d reverse tcp:%PORT% tcp:%PORT% >nul 2>&1
        if not errorlevel 1 (
            echo       Device %%d : OK
            set /a N+=1
        ) else (
            echo       Device %%d : FAILED
        )
    )
)
if "!N!"=="0" echo       [WARN] No device configured. Connect phone via USB.

echo.
echo ==================================================
echo   Done. Open the app on your phone(s).
echo   Accounts: 13800138000/123456  ^|  18384751224/yxc13228328561
echo   Keep the "SealTalk Mock Server" window open.
echo ==================================================
:end
pause
