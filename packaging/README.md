# Packaging

The unofficial fork's zip is built by `mkzip-fork.sh`:

- `update-binary.head`, `mount-helpers.sh` and `update-binary.tail` are joined into
  `update-binary`. It checks the device and Android version, leaves the payload in
  `/vendor/etc/pitykernel`, then writes and verifies `boot` of the active slot.
- `pitykernel-setup.rc` runs `setup.sh` as root after boot. It copies `ksud` and
  `99pitykernel.sh` to `/data/adb` and installs the two apps, once per version.
- `swap-kernel.py` replaces only the kernel in a known-good `boot.img`, so the
  header, ramdisk and dtb stay as they are.
- `sign-zip.py` signs the zip with AOSP's public testkey, which LineageOS test
  builds accept. It only stops recovery's warning.

The rest of this page describes Pipe's own zip, built by `mkzip-pity.sh` with
`update-binary`.

---

# Packaging a flashable zip

LineageOS 24.0 / Android 17. The release zip is a **raw boot image write**, not an AnyKernel3 repack. It
contains:

```
99pitykernel.sh                  memory/schedutil/v1.5 tuning + Kitsune cleanup (service.d)
boot.img                         complete image, header and clean ramdisk from template
PityKernelManager.apk            companion app (1.2.0)
KernelSU-Next-manager.apk        KernelSU-Next manager UAPI 6 (v3.4.2-405, signature 79e590…)
ksud                             KernelSU-Next ksud UAPI 6 (installed to /data/adb/ksud)
META-INF/com/google/android/update-binary
META-INF/com/google/android/updater-script
```

## Clean ramdisk (no Kitsune/Magisk)

Any raw boot repack inherits the template's ramdisk. If `TEMPLATE` is a
Kitsune/Magisk-patched boot image, its `magiskinit`, `.backup/` and `overlay.d/`
would be carried into the new image and conflict with KernelSU-Next.
`mkboot.sh` now detects that automatically: it restores `.backup/init` as
`/init`, drops `.backup/` and `overlay.d/` (including `.backup/.rmlist` entries),
and refuses to finish if any `magisk`/`kitsune` marker remains in the new
ramdisk. A clean LineageOS `boot.img` (for example the device's stock boot
backup) can be used directly as `TEMPLATE`.

## The `os_version` trap

AnyKernel3 calls `mkbootimg` without `--os_version/--os_patch_level`, so the
resulting image advertises `os_version=0`. The Qualcomm bootloader forwards that
value to the Keymaster TA; with `0` the TA rejects the key blob under
`/metadata/vold/metadata_encryption/key/` (`KM_ERROR_INVALID_KEY_BLOB`) and vold
fails with `init_user0_failed`, i.e. `/data` cannot be decrypted.

`mkboot.sh` therefore reads every header field from a **known-good boot image**
and only replaces kernel, ramdisk and DTB. The header is verified field by field
after packing.

## Build

You need a working `boot.img` from the same ROM (`TEMPLATE`) and AOSP
`mkbootimg.py` (`MKBOOTIMG`).

```bash
# 1. build the kernel (Image.gz + dtbs), see the main README
# 2. build the app
cd manager && ANDROID_HOME="$HOME/Android/Sdk" ./build.sh && cd ..
cp manager/build/PityKernelManager.apk packaging/
cp /path/to/KernelSU-Next-manager.apk packaging/   # v3.4.2-405 UAPI 6
cp /path/to/ksud packaging/ksud                    # ksud UAPI 6

# 3. create the zip
cd packaging
TEMPLATE=/mnt/Datos/lineage/out/target/product/flashlmdd/boot.img \
MKBOOTIMG=/mnt/almacen500/Proyectos/pity-tools/mkboot/mkbootimg.py \
./mkzip-pity.sh
```

`mkzip-pity.sh` calls `mkboot.sh` with `OUT_DIR` pointing at its work directory
and writes `boot.img` directly, so no intermediate `boot_pity.img` is left
inside the zip. Set `ZIP=` to choose the output path and `KSU_KSUS=` if `ksud`
is not at `packaging/ksud`. The bundled manager/ksud are the UAPI 6 pair
(v3.4.2-405); keep them matched to the kernel's `KERNEL_SU_UAPI_VERSION 6`.

`mkzip-pity.sh` signs the finished ZIP with the AOSP `testkey` (whole-file
signature, as required by Lineage recovery). It looks for the host
`signapk.jar`/`libconscrypt_openjdk_jni.so` and the key material in the
LineageOS tree; override `SIGNAPK_JAR`, `SIGNAPK_LIB` or `SIGN_KEY` if your
paths differ. Set `SIGN_ZIP=0` only for an intentionally unsigned build.

## Flashing

`update-binary`:

1. tries to mount `/data` and verifies it with `mountpoint`/`/proc/mounts`.
   If `/data` is available it creates `/data/adb/service.d`; if it is not
   (for example with locked FBE) it warns, still flashes `boot.img`, and skips
   the `/data` artifacts instead of aborting,
2. detects the active slot (`ro.boot.slot_suffix`),
3. backs up the current `boot` partition to
   `/sdcard/boot_backup-pity-<timestamp>.img` (falling back to
   `/data/local/tmp` and then `/tmp` when `/sdcard`/`/data` is unavailable),
4. extracts and writes `boot.img` with `dd ... conv=fsync` and verifies sha256,
5. when `/data` is mounted, cleans residual `/data/adb/magisk*` / `.magisk` / `stub.apk` without touching
   `/data/adb/ksu`, `/data/adb/modules` or `/data/adb/pitymanager`,
6. installs `ksud` UAPI 6 to `/data/adb/ksud`,
7. installs `99pitykernel.sh` into `/data/adb/service.d`,
8. copies `PityKernelManager.apk` and `KernelSU-Next-manager.apk` to `/sdcard`
   and `/data/local/tmp` and writes a one-shot `service.d` script that installs
   both on the next boot.

It never formats or repartitions `dtbo`, `super`, `data` or `metadata`; when
`/data` is mounted it only writes under `/data/adb`, `/data/local/tmp` and
`/sdcard` (and may keep a temporary `/tmp/boot_backup-pity-*.img` when it is
not). On boot,
`99pitykernel.sh` removes residual Kitsune/Magisk files under `/data/adb`
(`magisk`, `magisk.db*`, `.magisk`, `magisk32/64`, `magiskinit`, `stub.apk`)
while preserving `/data/adb/ksu`, `/data/adb/modules`,
`/data/adb/pitymanager`, `/data/adb/service.d` and `/data/adb/post-fs-data.d`.

> `update-binary` reports the `os_version` embedded in `boot.img` and warns if it
> is zero. Always build the zip with a **`TEMPLATE` from your own LineageOS 24.0
> (Android 17) ROM** so the header, patch level and clean ramdisk match your
> firmware.
>
> PityKernel v1.5 by **@pipecitooficial** adds the manual-hook `fstat` result
> hooks needed so `init` reads the `KERNEL_SU_RC` appended to `init.rc`, enables
> `CONFIG_EROFS_FS` (XATTR, POSIX ACL, SECURITY and LZ4 ZIP), and fixes the
> installer to mount `/data` before writing `/data/adb` (falling back to a
> boot-only install when `/data` cannot be mounted). It also enables
> `CONFIG_MEMCG`, `CONFIG_MEMCG_SWAP` and `CONFIG_PSI` so Android 17's cgroup v2
> memory controller works; Simple LMK remains the active low-memory killer.
