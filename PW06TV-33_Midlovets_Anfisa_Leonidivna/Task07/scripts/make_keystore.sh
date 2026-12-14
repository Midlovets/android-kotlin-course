#!/bin/sh
# Creates the signing key. Passwords are typed interactively and are not stored here.
cd "$(dirname "$0")/.." || exit 1
mkdir -p release
keytool -genkeypair -v -keystore release/pw06-release.jks -alias pw06 -keyalg RSA -keysize 2048 -validity 10000
