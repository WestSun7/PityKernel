#!/usr/bin/env bash
set -euo pipefail
cd /mnt/almacen500/Proyectos/PityKernel-23.2
export ARCH=arm64
export CROSS_COMPILE=aarch64-linux-gnu-
export CLANG_TRIPLE=aarch64-linux-gnu-
export LLVM_IAS=1
export CC=/mnt/almacen500/Proyectos/pity-tools/shim/clang
MAKEARGS=(O=out ARCH=arm64 CC="$CC" CLANG_TRIPLE=aarch64-linux-gnu- CROSS_COMPILE=aarch64-linux-gnu- LLVM_IAS=1 LD=ld.lld AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip)
echo "== start $(date)"
make "${MAKEARGS[@]}" -j4 Image.gz
make "${MAKEARGS[@]}" DTC=/usr/bin/dtc -j4 dtbs
KVER=$(cat out/include/config/kernel.release)
echo "== kernel release: $KVER"
cd packaging
export TEMPLATE=/mnt/Datos/lineage/out/target/product/flashlmdd/boot.img
export MKBOOTIMG=/mnt/almacen500/Proyectos/pity-tools/mkboot/mkbootimg.py
export ZIP=/mnt/almacen500/Proyectos/PityKernel-23.2/PityKernel-${KVER}-flashlmdd-LineageOS-24.0-v1.4-@pipecitooficial.zip
./mkzip-pity.sh
cd ..
sha256sum "PityKernel-${KVER}-flashlmdd-LineageOS-24.0-v1.4-@pipecitooficial.zip" > SHA256SUMS.txt
echo "== done $(date)"
