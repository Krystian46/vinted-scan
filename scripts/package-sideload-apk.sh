#!/usr/bin/env bash
# Align and sign a sideload APK with v1+v2+v3.
# apksigner must run after zipalign so Android 11+ keeps resources.arsc aligned.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="${ANDROID_HOME:-/home/ubuntu/android-sdk}"
BT="$SDK/build-tools/34.0.0"
IN_APK="${1:-$ROOT/app/build/outputs/apk/release/app-release.apk}"
OUT_APK="${2:-$ROOT/app/build/outputs/apk/release/vinted-scan-ps20-v4.apk}"
KS="$ROOT/keystore/vinted-scan.jks"
ALIGNED="$(mktemp --suffix=.apk)"

"$BT/zipalign" -f -p 4 "$IN_APK" "$ALIGNED"
"$BT/apksigner" sign \
  --ks "$KS" \
  --ks-key-alias vintedscan \
  --ks-pass "pass:${VINTED_SCAN_STORE_PASSWORD:?Set VINTED_SCAN_STORE_PASSWORD}" \
  --key-pass "pass:${VINTED_SCAN_KEY_PASSWORD:?Set VINTED_SCAN_KEY_PASSWORD}" \
  --v1-signing-enabled true \
  --v2-signing-enabled true \
  --v3-signing-enabled true \
  --min-sdk-version 21 \
  --out "$OUT_APK" \
  "$ALIGNED"
rm -f "$ALIGNED"

echo "===== zipalign ====="
"$BT/zipalign" -c -v 4 "$OUT_APK" | grep -E 'resources.arsc|Verification'
echo "===== apksigner default (APK minSdk) ====="
"$BT/apksigner" verify --verbose --print-certs "$OUT_APK" | head -20
echo "===== apksigner for API 30 ====="
"$BT/apksigner" verify --verbose --print-certs --min-sdk-version 30 --max-sdk-version 30 "$OUT_APK" | head -20
echo "Wrote $OUT_APK"
