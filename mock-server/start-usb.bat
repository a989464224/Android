@echo off
chcp 65001 >nul
cd /d "%~dp0"
setlocal EnableDelayedExpansion
set "ROOT=%~dp0.."
set "ADB=C:\Users\31485\AppData\Local\Android\Sdk\platform-tools\adb.exe"
set "PORT=8081"

echo ==================================================
echo   USB Mode - adb reverse (no hotspot needed)
echo ==================================================
echo.

where node >nul 2>&1
if errorlevel 1 (
    echo [ERROR] node not found in PATH.
    goto :end
)

echo [1/5] Switching BASE_URL to 127.0.0.1 ...
node "%~dp0switch-mode.js" usb
if errorlevel 1 goto :fail

echo [2/5] Building APK ...
pushd "%ROOT%"
call gradlew.bat assembleDebug --no-daemon
popd
if errorlevel 1 goto :fail

echo [3/5] Installing APK to all connected devices ...
set "N=0"
for /f "skip=1 tokens=1" %%d in ('%ADB% devices') do (
    %ADB% -s %%d install -r "%ROOT%\app\build\outputs\apk\debug\app-debug.apk" >nul 2>&1
    if not errorlevel 1 (
        echo       Device %%d : installed
        set /a N+=1
    ) else (
        echo       Device %%d : FAILED
    )
)
if "!N!"=="0" echo       [WARN] No device installed. Connect phones via USB first.

echo [4/5] Starting mock server ...
set "OLDPID="
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":%PORT% " ^| findstr "LISTENING"') do set "OLDPID=%%a"
if defined OLDPID (
    echo       Killing old server PID=!OLDPID!
    taskkill /PID !OLDPID! /F >nul 2>&1
    ping -n 2 127.0.0.1 >nul
)
start "SealTalk Mock Server" cmd /k "node server.js"
ping -n 3 127.0.0.1 >nul

echo       Health check ...
set "CODE="
for /f %%a in ('curl -s -m 5 -o nul -w "%%{http_code}" http://127.0.0.1:%PORT%/ 2^>nul') do set "CODE=%%a"
if "!CODE!"=="200" (
    echo       Server is UP ^(HTTP 200^).
) else (
    echo       [WARN] Server did not return 200 ^(code=!CODE!^). Check the server window.
)

echo [5/5] Setting adb reverse on every device ...
for /f "skip=1 tokens=1" %%d in ('%ADB% devices') do (
    %ADB% -s %%d reverse tcp:%PORT% tcp:%PORT% >nul 2>&1
    if not errorlevel 1 (
        echo       Device %%d : reverse OK
    ) else (
        echo       Device %%d : reverse FAILED
    )
)

echo.
echo ==================================================
echo   USB mode ready. Open the app on both phones.
echo   Keep the "SealTalk Mock Server" window open.
echo   Accounts: 13800138000/123456 ^| 18384751224/yxc13228328561
echo ==================================================
goto :end
:fail
echo [ERROR] Setup failed. See messages above.
:end
pause
