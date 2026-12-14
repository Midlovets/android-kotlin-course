@echo off
rem Creates the signing key. Passwords are typed interactively and are not stored here.
rem keytool comes with the JDK; in Android Studio it is in "<Android Studio>\jbr\bin".
pushd "%~dp0.."
if not exist release mkdir release
keytool -genkeypair -v -keystore release\pw06-release.jks -alias pw06 -keyalg RSA -keysize 2048 -validity 10000
popd
