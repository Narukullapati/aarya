@echo off
rem TV Launcher ADB helper. Usage:
rem   scripts\tv-launcher.bat ^<command^> [adb-target]
rem
rem Commands: build ^| install ^| launch ^| home ^| uninstall ^| logs ^| deploy ^| devices
rem [adb-target] may be an IP:port (runs adb connect first) or a serial (adb -s).
setlocal
cd /d "%~dp0\.."

set "PKG=com.aarya.tvlauncher"
set "ACTIVITY=.MainActivity"
set "DEBUG_APK=app\build\outputs\apk\debug\app-debug.apk"
set "RELEASE_APK=app\build\outputs\apk\release\app-release.apk"
set "TARGET=%~2"
set "ADB=adb"
if defined TARGET (
    echo %TARGET% | find ":" >nul
    if %errorlevel%==0 (
        adb connect %TARGET%
    ) else (
        set "ADB=adb -s %TARGET%"
    )
)

if "%~1"=="build"     goto build
if "%~1"=="install"   goto install
if "%~1"=="launch"    goto launch
if "%~1"=="home"      goto home
if "%~1"=="uninstall" goto uninstall
if "%~1"=="logs"      goto logs
if "%~1"=="deploy"    goto deploy
if "%~1"=="devices"   goto devices
echo Usage: %~nx0 ^<build^|install^|launch^|home^|uninstall^|logs^|deploy^|devices^> [adb-target]
exit /b 1

:build
if /i "%BUILD%"=="release" (call gradlew.bat assembleRelease) else (call gradlew.bat assembleDebug)
goto end

:install
if exist "%RELEASE_APK%" (set "APK=%RELEASE_APK%") else if exist "%DEBUG_APK%" (set "APK=%DEBUG_APK%") else (echo No APK built yet. Run: %~nx0 build & exit /b 1)
echo Installing %APK%
%ADB% install -r "%APK%"
goto end

:launch
%ADB% shell am start -n %PKG%/%ACTIVITY%
goto end

:home
%ADB% shell cmd role add-role-holder android.app.role.HOME %PKG% 2>nul
if %errorlevel%==0 (
    echo Default HOME set to %PKG%
) else (
    echo Role manager unavailable; opening the home-picker. Pick "TV Launcher" then "Always".
    %ADB% shell am start -a android.intent.action.MAIN -c android.intent.category.HOME
)
goto end

:uninstall
%ADB% uninstall %PKG%
goto end

:logs
%ADB% logcat -s AndroidRuntime:E
goto end

:deploy
call %~f0 build || exit /b 1
call %~f0 install %2 || exit /b 1
call %~f0 launch %2
goto end

:devices
%ADB% devices -l
goto end

:end
endlocal
