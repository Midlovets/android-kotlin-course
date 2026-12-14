@echo off
pushd "%~dp0.."
call gradlew.bat clean assembleProdRelease bundleProdRelease
if errorlevel 1 (popd & exit /b 1)
echo.
dir app\build\outputs\apk\prod\release\*.apk
dir app\build\outputs\bundle\prodRelease\*.aab
dir app\build\outputs\mapping\prodRelease\mapping.txt
popd
