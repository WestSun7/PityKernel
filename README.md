# PityKernel, unofficial fork (v1.5-fork.1)

An unofficial fork of [PityKernel](https://github.com/pipeprogamer89/PityKernel)
v1.5 by **Pipe (@pipecitooficial)**, for the LG V50 ThinQ (`flashlmdd`) on
LineageOS 24.0 / Android 17. The kernel, its features and the Manager app are
Pipe's work; this fork changes only what is listed below. It is not made, checked
or supported by Pipe, so please report problems with it here, not to them.

[한국어](#한국어) · [Original README](#pitykernel)

| Different | Upstream v1.5 | This fork |
|---|---|---|
| Apps, `ksud` and `99pitykernel.sh` | Skipped when recovery cannot open the encrypted `/data`, as in LineageOS recovery | The zip leaves them in `/vendor/etc/pitykernel`, and they are installed once Android is up |
| PityKernel Manager | 1.2.0: Spanish only; "restart ZRAM" can leave zram off | 1.3.2: Spanish, English, Korean; ZRAM, CPU/GPU limit and display fixes |

The kernel is upstream v1.5: same configuration and the same code in every
function. That includes `ksud` starting at boot and EROFS. The one source change
in the kernel turns off a compiler warning in `qcacld-3.0`, so that it builds with
Clang 23.

Known issue, as in upstream: the Manager's "pin critical threads" button
calls `set_cpus_allowed_ptr()` inside `rcu_read_lock()`
(`drivers/soc/qcom/tricluster.c`), which may cause kernel warnings.

### Install

For `lineage-24.0-20261230-UNOFFICIAL-flashlmdd` only. It also goes over
an earlier version of this fork.

1. Keep your ROM's `boot.img` on the PC. Recovery lives in the same partition as
   the kernel, so if the phone does not start, fastboot is the way back.
2. `adb reboot sideload`, then `adb sideload PityKernel-v1.5-fork.1-flashlmdd-LineageOS-24.0.zip`.
3. Reboot and unlock the phone. The apps and the tuning script are installed
   about a minute later; the log is `/data/adb/pitykernel/setup.log`.

The zip is signed with AOSP's public testkey so that recovery accepts it. Anyone
can sign with that key, so check the SHA-256 from the release instead.

To go back: `fastboot flash boot_a boot.img` or `boot_b`, whichever slot is
active (`fastboot getvar current-slot`).

The Manager here is `com.pitykernel.manager.ko` and installs beside Pipe's
`com.pitykernel.manager`. Allow root for it in KernelSU-Next.

### Build

Clang/LLD 23.1.7 from [kernel.org](https://mirrors.edge.kernel.org/pub/tools/llvm/),
with the commands in [Build from source](#build-from-source). Then
[`packaging/mkzip-fork.sh`](packaging/mkzip-fork.sh) makes the zip.

### 한국어

Pipe(@pipecitooficial)님의 [PityKernel](https://github.com/pipeprogamer89/PityKernel)
v1.5를 바탕으로 한 **비공식 포크**입니다. LG V50 ThinQ(`flashlmdd`), LineageOS 24.0(안드로이드 17)용입니다.
커널과 기능, Manager 앱은 Pipe님이 만들었고, 여기서는 아래만 바꿨습니다.
Pipe님이 만들거나 확인한 버전이 아니니, 이 버전의 문제는 Pipe님이 아니라 여기에 알려 주세요.

| 다른 점 | 원본 v1.5 | 이 포크 |
|---|---|---|
| 앱 두 개, `ksud`, `99pitykernel.sh` | LineageOS 리커버리처럼 암호화된 `/data`를 못 열면 설치를 건너뜀 | `/vendor/etc/pitykernel`에 넣어 두고 안드로이드가 켜진 뒤 설치 |
| PityKernel Manager | 1.2.0: 스페인어만 있고, ZRAM 다시 시작을 누르면 zram이 꺼진 채로 남을 수 있음 | 1.3.2: 스페인어, 영어, 한국어. ZRAM, CPU/GPU 제한, 표시 버그 수정 |

커널은 원본 v1.5와 설정이 같고 모든 함수의 코드가 같습니다. 부팅할 때 `ksud`가 켜지는 것과 EROFS도 그대로 들어 있습니다.
커널 소스에서 바꾼 것은 Clang 23으로 빌드되도록 `qcacld-3.0`의 컴파일러 경고 하나를 끈 것뿐입니다.

**설치** (`lineage-24.0-20261230-UNOFFICIAL-flashlmdd` 전용, 이 포크의 이전 버전 위에 그대로 설치 가능)

1. ROM의 `boot.img`를 PC에 준비합니다. 리커버리가 커널과 같은 파티션에 있어서, 폰이 안 켜지면 fastboot으로 되돌려야 합니다.
2. `adb reboot sideload` 후 `adb sideload PityKernel-v1.5-fork.1-flashlmdd-LineageOS-24.0.zip`
3. 재부팅하고 잠금을 풉니다. 1분쯤 뒤에 앱과 튜닝 스크립트가 설치됩니다. 기록은 `/data/adb/pitykernel/setup.log`에 남습니다.

zip은 리커버리가 받아들이도록 AOSP 공개 테스트 키로 서명했습니다. 누구나 쓸 수 있는 키이니, 파일이 맞는지는 릴리스의 SHA-256으로 확인하세요.

**되돌리기:** `fastboot getvar current-slot`으로 슬롯을 확인하고 `fastboot flash boot_a boot.img` 또는 `boot_b`.

Manager 앱은 `com.pitykernel.manager.ko`라서 Pipe님의 원본 앱과 따로 설치됩니다. KernelSU-Next에서 루트를 허용해 주세요.

---

# PityKernel

Custom **Linux 4.14.357-openela** kernel for the **LG V50 ThinQ (`flashlmdd`)**
running **LineageOS 24.0 (Android 17)**, plus **PityKernel Manager**, a small companion app to
tune it from the device.

Built on top of [LineageOS/android_kernel_lge_sm8150](https://github.com/LineageOS/android_kernel_lge_sm8150)
(branch `lineage-23.2`) with memory, display, GPU and security changes aimed at
daily use on the Snapdragon 855.

```
uname -r  ->  4.14.357-openela-PityKernel+
```

| | |
|---|---|
| **Device** | LG V50 ThinQ — `flashlmdd` (SM8150 / Snapdragon 855) |
| **ROM** | LineageOS 24.0 (Android 17) |
| **Kernel** | 4.14.357 + OpenELA patches |
| **Base** | LineageOS `android_kernel_lge_sm8150`, branch `lineage-23.2`, commit `3f945568a` |
| **Author** | **@pipecitooficial** |
| **App** | `com.pitykernel.manager` (GPL-3.0) |

---

## Screenshots

<p align="center">
  <img src="docs/screenshots/1.jpg" width="24%" alt="PityKernel Manager — screenshot 1">
  <img src="docs/screenshots/2.jpg" width="24%" alt="PityKernel Manager — screenshot 2">
  <img src="docs/screenshots/3.jpg" width="24%" alt="PityKernel Manager — screenshot 3">
  <img src="docs/screenshots/4.jpg" width="24%" alt="PityKernel Manager — screenshot 4">
</p>

---

## Download

Grab the flashable zip from the [**Releases**](../../releases) page:

- `PityKernel-4.14.357-openela-PityKernel+-flashlmdd-LineageOS-24.0-v1.5-@pipecitooficial.zip` — raw `boot.img` (ramdisk stock limpio) + tuning script + both APKs
- `PityKernelManager.apk` — the companion app (1.2.0)
- `KernelSU-Next-manager.apk` — KernelSU-Next manager (v3.4.2-405, UAPI 6) required for root
- `SHA256SUMS.txt` — checksums

> **Guía de instalación paso a paso (español):** [`docs/INSTALL.md`](docs/INSTALL.md)

The zip is meant for the **LineageOS recovery**. It writes the **active `boot` slot**
and backs up the current one to `/sdcard/boot_backup-pity-<timestamp>.img` before
touching anything (falling back to `/data/local/tmp` or `/tmp` when
`/sdcard`/`/data` is unavailable). It does **not** format or repartition `dtbo`,
`super`, `data` or `metadata`; when `/data` is mounted the installer only writes
under `/data/adb`, `/data/local/tmp` and `/sdcard`.

### Flash

Tested on **LineageOS 24.0 (Android 17)**. Flash from the **LineageOS recovery** included
with the ROM, either via **ADB sideload** or from the **sdcard/internal storage**
in the recovery.

> The ZIP is signed with the AOSP `testkey`, which this ROM's
> `/system/etc/security/otacerts.zip` accepts. If `/data` cannot be mounted in
> recovery (metadata encryption without vold), `update-binary` still flashes
> `boot.img` but skips `ksud`, `99pitykernel.sh` and the APKs with a warning;
> install those after boot via ADB **if KernelSU is already installed**. On a
> first install, without `/data` mounted `ksud` cannot be placed and KernelSU
> will not start; use a recovery that mounts `/data` or follow the
> [installation guide](docs/INSTALL.md). Otherwise it installs them as described below.

1. Reboot to **LineageOS recovery**.
2. Flash the zip:
   - **ADB sideload**: choose **Apply update → Apply from ADB**, then run:

     ```bash
     adb sideload 'PityKernel-4.14.357-openela-PityKernel+-flashlmdd-LineageOS-24.0-v1.5-@pipecitooficial.zip'
     ```

   - **From sdcard**: choose **Apply update → Apply from internal storage/sdcard**
     and select the zip.
3. Reboot to system.
4. Verify:

```bash
adb shell 'uname -r'          # 4.14.357-openela-PityKernel+
adb shell 'ls /sys/class/kcal'
```

When `/data` is mounted, the zip also copies `KernelSU-Next-manager.apk`
(v3.4.2-405, UAPI 6) and `PityKernelManager.apk` (1.2.0) to `/sdcard` and
`/data/local/tmp`, installs both on the first boot, and installs the matching
`ksud` UAPI 6 into `/data/adb/ksud`. This kernel uses KernelSU-Next UAPI 6:
**do not update the manager/ksud to UAPI 7** or modules/Zygisk will stop
starting. Open **KernelSU-Next** and grant root; `su` becomes available after
that.

> **Kitsune Mask / Magisk conflict:** the `boot.img` in this zip has a clean
> LineageOS ramdisk (`/init -> /system/bin/init`, no `.backup/` or `overlay.d/`).
> Do not reuse a Kitsune/Magisk-patched `boot.img` as template. If Kitsune is
> still in `/data/adb`, remove only its leftovers (`/data/adb/magisk`,
> `/data/adb/magisk.db`, `/data/adb/.magisk`, ...) without touching
> `/data/adb/ksu`, `/data/adb/modules` or `/data/adb/pitymanager`;
> `99pitykernel.sh` also performs this cleanup on boot. See
> [`docs/KITSUNE_MIGRATION.md`](docs/KITSUNE_MIGRATION.md) for the full cleanup,
> flashing and verification steps.

To roll back, restore the backup boot image written by the installer
(`/sdcard/boot_backup-pity-<timestamp>.img`) to the `boot` partition, or restore
the stock boot image of your ROM using fastboot or your usual method.

---

## What's new in v1.5

- **KernelSU `init.rc` injection fixed**: the manual-hook build now installs
  the missing post-`fstat` result hooks for `newfstat`/`fstat64`, so `init`
  sees `st_size` extended by the `KERNEL_SU_RC` and `module_rc` bytes and
  reaches EOF. This makes `ksud` start and `/data/adb/service.d` run.
- **Installer `/data`**: `update-binary` tries to mount `/data`. If it is
  available, it creates `/data/adb/service.d` and installs `ksud`,
  `99pitykernel.sh` and the APK one-shot script. If it is not (for example a
  metadata-encrypted `/data` in recovery), it still flashes `boot.img`, keeps a
  backup in `/tmp`, and skips the data artifacts with a warning instead of
  aborting. The packaged ZIP is signed with the AOSP `testkey` for Lineage
  recovery.
- **EROFS enabled**: `CONFIG_EROFS_FS` with XATTR, POSIX ACL, SECURITY and LZ4
  ZIP support is built in. This EROFS implementation does not include
  LZMA/DEFLATE or newer chunked-file features.

## What's new in v1.4

- **LineageOS 24.0 / Android 17 adaptation** by **@pipecitooficial**:
  enabled `CONFIG_MEMCG`, `CONFIG_MEMCG_SWAP` and `CONFIG_PSI` so the cgroup v2
  memory controller works on Android 17. Simple LMK stays active as the
  low-memory killer.
- **Android 17 boot packaging**: the flashable zip is built against the new
  LineageOS 24.0 `boot.img` template, preserving `os_version=17.0.0` and the
  matching patch level while keeping the clean LineageOS ramdisk.

Included from v1.3:

- **LineageOS 23.2 / Android 16 port**: rebased on `lineage-23.2` for
  `flashlmdd`, with the refreshed SM8150 drivers, DTS and
  `4.14.357-openela` (was `4.14.355-openela`).
- **Android 16 boot packaging**: `mkboot.sh` preserves the ROM's own header
  (`os_version` / patch level) from the stock template, and `update-binary`
  no longer requires the Android 15 `os_version` (`a601001e`); it only warns
  when the value is zero. The zip also bundles a `SHA256SUMS` manifest and
  verifies `boot.img` before flashing.
- **Manager 1.2.0**: about screen updated for `4.14.357-openela` (same app
  version and feature set as v1.2).

Included from v1.2:

- **Simple LMK**: reclaim threshold `pressure >= 95` (instead of only `100`),
  `needs_reclaim` cleared before `scan_and_kill()`, `MINFREE=384` MiB and a
  race-free 5 s delayed-work fallback that requests reclaim when
  `si_mem_available() < 100` MiB or a request is still pending.
- **VM / zram single source**: `vm.swappiness=100`,
  `vm.watermark_scale_factor=100` (Manager slider max 150),
  `vm.page-cluster=2`. Old `/data/adb/pitymanager/preset.sh` values are
  migrated/clamped at boot by `99pitymanager.sh`.
- **Docs / diagnostics**: PSI is enabled (`CONFIG_PSI=y`) for Android 17
  compatibility, so the Manager can probe `/proc/pressure/memory`. Vendor HAL issues
  (Bluetooth VINTF, fingerprint `Session::Session`, camera provider 2.4) and
  pstore/ramoops DT reservation are tracked separately in
  [`docs/VENDOR_HAL_DIAGNOSTICS.md`](docs/VENDOR_HAL_DIAGNOSTICS.md).
- **Clean ramdisk**: `mkboot.sh` strips Kitsune/Magisk from the template
  ramdisk (restores `.backup/init`, removes `.backup/` + `overlay.d/`) and
  fails the build if any Magisk/Kitsune marker remains.
- **Packaging fixes**: no stray `boot_pity.img` inside the zip, both APKs
  bundled; `99pitykernel.sh` removes residual Magisk/Kitsune files under
  `/data/adb` without touching KernelSU, modules or the Manager data.

For reference, PityKernel v1.1 introduced:

| Feature | Control | Default |
|---|---|---|
| **KernelSU-Next** (manual hooks, 4.14 non-GKI) | KernelSU-Next app | active |
| **Simple LMK** | `/sys/module/lowmemorykiller/parameters/minfree` | active |
| **CASS** (Capacity Aware Superset Scheduler) | automatic | active |
| **Tri-cluster API + cpumasks** | `/sys/kernel/tricluster/{little,big,prime,affinity}` | read-only |
| **devfreq GPU boost** | `/sys/module/devfreq_boost/parameters/{boost_freq,boost_ms}` | 499 MHz / 80 ms |
| **CAF CPU boost** | `/sys/module/cpu_boost/parameters/input_boost_ms` | off until configured |
| **Adrenoboost** | `/sys/module/governor_msm_adreno_tz/parameters/adrenoboost` | 0 |
| **Wakelock Blocker v1.1.0** | `/sys/class/misc/boeffla_wakelock_blocker/` | empty (blocks nothing) |
| **Dynamic Fsync** | `/sys/kernel/dyn_fsync/dyn_fsync_active` | 0 (off) |

Notes:

- **KernelSU-Next** uses manual hooks on 4.14 non-GKI (`fs/exec.c`, `fs/open.c`,
  `fs/stat.c`, `fs/read_write.c`, `drivers/input/input.c`, `kernel/reboot.c`,
  `kernel/sys.c`). Use the bundled manager (v3.4.2-405, UAPI 6, signature
  `79e590…`) with the bundled `ksud` UAPI 6; `su` starts responding after that.
  Do not switch to a UAPI 7 manager/ksud.
- **Simple LMK** replaces the old lowmemorykiller, so the defconfig disables
  `ANDROID_LOW_MEMORY_KILLER`; `MEMCG` and `PSI` remain enabled for Android 17
  cgroup v2 and userspace compatibility.
- **Dynamic Fsync** starts at `0`, so `fsync()` keeps blocking and a power loss
  should not corrupt `/data`. Enable it from the Manager if write speed matters.

---

## Features

### Display — KCAL

A new SDE driver (`drivers/gpu/drm/msm/sde/sde_kcal.c`) programs the DSPP PCC
block with an S3.15 3×3 matrix (RGB gains + BT.601 saturation + contrast/value).
Two interfaces are exposed:

```
/sys/class/kcal/                     native, extended range
  red green blue   0..2047   (256 = neutral)
  sat              0..511    (255 = neutral)   alias: saturation
  val              0..511    (255 = neutral)   alias: value
  con              0..511    (255 = neutral)   alias: contrast

/sys/devices/platform/kcal_ctrl.0/   classic layout probed by FKM / Kernel Adiutor
  kcal  kcal_sat  kcal_val  kcal_cont  kcal_min  kcal_enable
```

```bash
echo 300 > /sys/class/kcal/red        # warmer
echo 220 > /sys/class/kcal/sat        # less saturated
echo 256 > /sys/class/kcal/red
echo 255 > /sys/class/kcal/sat        # reset
```

The matrix is only written when at least one value differs from neutral, so the
hardware stays untouched by default.

### GPU — Adreno 640

- **v2 boards** (`sm8150-v2.dtsi`): `gpu-pwrlevels-0` level 0 goes from 585 to
  **675 MHz**. The OPP already existed in `gpu_opp_table_v2`; the number of levels
  is kept at 6 so the GMU/AOP indices stay aligned.
- **v1 boards** (`sm8150-gpu.dtsi`): adds the `opp-675000000 @ TURBO_L1` entry and
  moves level 0 from 600 to 675 MHz.
- **CA jump**: `qcom,enable-ca-jump`, `qcom,ca-target-pwrlevel = <1>`,
  `qcom,ca-busy-penalty = <12000>` — with a busy render context the GPU jumps
  straight to the high level instead of ramping up one step at a time.

750 MHz does not exist on SM8150: KGSL sends an index to the GMU, the GMU votes
`gfx.lvl` over RPMh, and the GPU PLL is owned by the AOP. 675 MHz is the
documented ceiling of the Adreno 640 and the value already present in this tree.

### Memory — zram

- `CONFIG_CRYPTO_LZ4HC=y` and `CONFIG_CRYPTO_ZSTD=y`, so `lz4hc` and `zstd` are
  available to zram (`lz4` stays the kernel default).
- MEMCG, MEMCG_SWAP and PSI enabled for Android 17; `zram` writeback disabled.
- Tuning script sets `vm.swappiness=100`, `vm.watermark_scale_factor=100`,
  `vm.page-cluster=2` and extends `schedutil` `down_rate_limit_us` to 30 ms
  (the fast ramp-up set by perfd is left alone).

### Config / hardening

Debug and profiling overhead removed for production use:

```
DEBUG_INFO  PAGE_OWNER  SCHEDSTATS  IOMMU_DEBUG*  IOMMU_TESTS  LKDTM  IPC_LOGGING
```

while keeping `SLAB_FREELIST_HARDENED/RANDOM`, `FORTIFY_SOURCE`,
`HARDENED_USERCOPY`, `ARM64_SW_TTBR0_PAN`, `RANDOMIZE_BASE`, `MODULE_SIG_FORCE`,
`STATIC_USERMODEHELPER`, `PANIC_ON_OOPS` and adding `BUG_ON_DATA_CORRUPTION`.
`CONFIG_DEBUG_FS` is kept.

### PityKernel Manager

The app bundled in the zip (`manager/` in this repo, v1.2.0) exposes KCAL,
schedutil per-cluster limits, Adreno governor and frequency limits, zram
algorithm/swap, thermal zones and three presets (*Battery saver*, *Daily smooth*,
*Game 675 MHz*). The **System → PityKernel · extras** tab adds Adrenoboost, CPU
and devfreq boost, Wakelock Blocker, Dynamic Fsync and tri-cluster info.
It only enables writes when `uname -r` contains `PityKernel`, and needs root
(KernelSU-Next or Magisk) for changes.

---

## Build from source

### Requirements

- AArch64 cross toolchain and **Clang** (the tree is built with Clang + LLD + LLVM IAS)
- `dtc` with **device-tree overlay/plugin** support (the in-tree `dtc` lacks it)
- Python 3, `zip`, standard kernel build dependencies
- ~10 GB free space

### Kernel

```bash
export ARCH=arm64
export CROSS_COMPILE=aarch64-linux-gnu-
export CC=clang
export CLANG_TRIPLE=aarch64-linux-gnu-
export LLVM_IAS=1

make O=out ARCH=arm64 vendor/lineageos_flash_defconfig

make -j"$(nproc)" O=out ARCH=arm64 \
  CC=clang LLVM_IAS=1 CLANG_TRIPLE=aarch64-linux-gnu- CROSS_COMPILE=aarch64-linux-gnu- \
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip LD=ld.lld \
  Image.gz

# LGE overlays need an external dtc with plugin support
make -j"$(nproc)" O=out ARCH=arm64 \
  CC=clang LLVM_IAS=1 CLANG_TRIPLE=aarch64-linux-gnu- CROSS_COMPILE=aarch64-linux-gnu- \
  AR=llvm-ar NM=llvm-nm OBJCOPY=llvm-objcopy OBJDUMP=llvm-objdump STRIP=llvm-strip LD=ld.lld \
  DTC=/usr/bin/dtc dtbs
```

Outputs: `out/arch/arm64/boot/Image.gz`, `out/arch/arm64/boot/dts/qcom/*.dtb`.

> **Note on newer Clang:** Clang 21+ turns some legacy warnings into errors. The
> tree already carries the small environment patches used for the release build:
> `scripts/mkcompile_h`, `scripts/sign-file.c`, `scripts/extract-cert.c`,
> `Makefile` (`-Wno-default-const-init-var-unsafe`), plus `CFLAGS_*.o` in
> `techpack/audio/asoc/codecs/Kbuild` and `drivers/staging/qcacld-3.0/Kbuild`.

### Packing a flashable zip

`packaging/` contains the on-device installer and tuning script used by the
release. See [`packaging/README.md`](packaging/README.md) for the zip layout and
the important `os_version` / `os_patch_level` detail (getting it wrong breaks
`/data` decryption with `init_user0_failed`).

### App

See [`manager/README.md`](manager/README.md). It builds with the Android SDK only:

```bash
cd manager
ANDROID_HOME="$HOME/Android/Sdk" ./build.sh
```

---

## Repository layout

```
arch/ drivers/ fs/ kernel/ mm/ net/ ...   kernel source (GPL-2.0)
manager/                                  PityKernel Manager app (GPL-3.0)
packaging/                                zip installer, tuning and build scripts
docs/                                     technical notes
README.md
COPYING                                   GPL-2.0 (kernel)
```

## Known limits

- **`MODULE_SIG_FORCE=y`**: `.ko` files signed with another key will not load. On
  `flashlmdd` touch, panel, Wi-Fi and most drivers are built-in, so no functional
  loss is expected.
- GPU overclocking beyond 675 MHz is not possible from the kernel (AOP owns the PLL).
- **Vendor HALs and pstore/ramoops** (Bluetooth VINTF `IBluetoothHci/default`,
  fingerprint `Session::Session`, `camera.provider@2.4`, DT reserved-memory
  ramoops) are vendor/ROM integration issues, **not kernel bugs**. See
  [`docs/VENDOR_HAL_DIAGNOSTICS.md`](docs/VENDOR_HAL_DIAGNOSTICS.md).

## Credits

- [LineageOS](https://github.com/LineageOS) — `android_kernel_lge_sm8150` base
- [OpenELA](https://www.openela.org/) — 4.14 stable patches
- LG / Qualcomm — original SM8150 sources and firmware interfaces
- KCAL interface layout compatible with franciscofranco's KCAL and FKM probes

## License

- Kernel: **GPL-2.0** — see [`COPYING`](COPYING).
- PityKernel Manager: **GPL-3.0** — see [`manager/LICENSE`](manager/LICENSE).

This project is not affiliated with LG, Qualcomm or LineageOS. Flashing custom
software is at your own risk.
