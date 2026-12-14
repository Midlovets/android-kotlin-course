#!/bin/sh
cd "$(dirname "$0")/.." || exit 1
./gradlew clean assembleProdRelease bundleProdRelease || exit 1
ls -l app/build/outputs/apk/prod/release/*.apk
ls -l app/build/outputs/bundle/prodRelease/*.aab
ls -l app/build/outputs/mapping/prodRelease/mapping.txt
