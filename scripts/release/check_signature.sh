#!/usr/bin/env bash
# Stops unless the APK is signed with the key of the releases that people have installed.
# Another key would mean that nobody could update without removing the app and its data first.
set -euo pipefail
expected=ed16b8cca6d12fe376f8e7e478f1c8bcc17c75443b5a98f8fc4227aa985b1a26  # certificate of v0.0.16, public
apksigner=$(ls "$ANDROID_HOME"/build-tools/*/apksigner | sort -V | tail -1)
found=$("$apksigner" verify --print-certs "$1" | grep -m1 'certificate SHA-256' | awk '{print $NF}')
echo "Certificate of this APK: $found"
echo "Certificate of v0.0.16:  $expected"
if [ "$found" != "$expected" ]; then
  echo "::error::The key in the secrets is not the release key"
  exit 1
fi
echo "Same key."
