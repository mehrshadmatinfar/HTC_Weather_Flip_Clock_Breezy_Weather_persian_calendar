#!/usr/bin/env bash
# Sign a local build with your own Android key. apksigner prompts for passwords.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_BUILD_TOOLS:?Set ANDROID_BUILD_TOOLS to your SDK build-tools directory}"
: "${KEYSTORE:?Set KEYSTORE to the absolute path to your signing key}"
output=build/HTC-Weather-1.3.1.apk
"$ANDROID_BUILD_TOOLS/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
"$ANDROID_BUILD_TOOLS/apksigner" sign --ks "$KEYSTORE" --out "$output" build/aligned.apk
"$ANDROID_BUILD_TOOLS/apksigner" verify --verbose --print-certs "$output"
"$ANDROID_BUILD_TOOLS/zipalign" -c -p 4 "$output"
