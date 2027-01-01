#!/usr/bin/env bash
# Build the flashable zip of the unofficial fork.
#
#   TEMPLATE     known-good LineageOS 24.0 boot.img (kernel gets replaced)
#   IMAGE        Image.gz (default: ../out/arch/arm64/boot/Image.gz)
#   MANAGER_APK  PityKernelManager.apk (manager/build.sh)
#   KSUN_APK     KernelSU-Next v3.4.2-405 manager apk
#   KSUD         matching ksud (UAPI 6)
#   VERSION      version string
#   ZIP          output path
#   SIGN_KEY     optional: path without extension of a .pk8/.x509.pem pair, such
#                as AOSP's public testkey, to sign for recovery
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
IMAGE="${IMAGE:-$HERE/../out/arch/arm64/boot/Image.gz}"
: "${TEMPLATE:?}" "${MANAGER_APK:?}" "${KSUN_APK:?}" "${KSUD:?}" "${VERSION:?}" "${ZIP:?}"
W="$(mktemp -d)"
trap 'rm -rf "$W"' EXIT
python3 "$HERE/swap-kernel.py" "$TEMPLATE" "$IMAGE" "$W/boot.img"
cp "$KSUN_APK" "$W/KernelSU-Next-manager.apk"
cp "$MANAGER_APK" "$W/PityKernelManager.apk"
cp "$KSUD" "$W/ksud"
cp "$HERE/99pitykernel.sh" "$HERE/setup.sh" "$HERE/pitykernel-setup.rc" "$W/"
cp "$HERE/../COPYING" "$W/COPYING"
cp "$HERE/ZIP-NOTICE" "$W/NOTICE"
echo "$VERSION" > "$W/version"
U="$W/META-INF/com/google/android"
mkdir -p "$U"
cat "$HERE/update-binary.head" "$HERE/mount-helpers.sh" "$HERE/update-binary.tail" > "$U/update-binary"
echo "# update-binary is a shell script" > "$U/updater-script"
(cd "$W" && sha256sum boot.img KernelSU-Next-manager.apk PityKernelManager.apk ksud \
  99pitykernel.sh setup.sh pitykernel-setup.rc version > SHA256SUMS)
find "$W" -exec touch -d '2026-12-31 00:00:00 UTC' {} +
rm -f "$ZIP"
(cd "$W" && zip -qrX9 "$ZIP" .)
if [ -n "${SIGN_KEY:-}" ]; then
  python3 "$HERE/sign-zip.py" "$ZIP" "$ZIP.signed" "$SIGN_KEY.pk8" "$SIGN_KEY.x509.pem"
  mv "$ZIP.signed" "$ZIP"
  python3 "$HERE/sign-zip.py" --verify "$ZIP" "$SIGN_KEY.x509.pem"
fi
sha256sum "$ZIP"
