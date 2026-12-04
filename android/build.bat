@echo off
setlocal
cd /d "%~dp0"

rem 需要 JDK 17 和 Android SDK 34。
rem 先把 JAVA_HOME / ANDROID_HOME 设成你自己的路径，不要把本机路径提交到仓库。

if not defined JAVA_HOME (
  echo [ERROR] 请先设置 JAVA_HOME，指向 JDK 17 的安装目录。
  goto failed
)
if not defined ANDROID_HOME if defined ANDROID_SDK_ROOT set "ANDROID_HOME=%ANDROID_SDK_ROOT%"
if not defined ANDROID_HOME (
  echo [ERROR] 请先设置 ANDROID_HOME，指向 Android SDK 34 的安装目录。
  goto failed
)

if not exist "app\src\main\assets" mkdir "app\src\main\assets"
copy /Y "..\index.html" "app\src\main\assets\index.html" >nul
echo [1/2] copied latest index.html into assets

echo [2/2] gradle assembleDebug ...
if defined GRADLE_HOME (
  call "%GRADLE_HOME%\bin\gradle.bat" assembleDebug --no-daemon --console=plain
) else (
  call gradle assembleDebug --no-daemon --console=plain
)
if errorlevel 1 goto failed

copy /Y "app\build\outputs\apk\debug\app-debug.apk" "..\拾尽校园事.apk" >nul
echo.
echo OK   APK = ..\拾尽校园事.apk
pause
exit /b 0

:failed
echo.
echo BUILD FAILED - see errors above
pause
exit /b 1
