@echo off
cd /d "%~dp0"
if not exist "app\src\main\assets" mkdir "app\src\main\assets"
copy /Y "..\index.html" "app\src\main\assets\index.html" >nul
echo Copied index.html into app\src\main\assets\
echo Now run build.bat to rebuild the APK.
pause