# Guía de instalación — PityKernel v1.5

**Dispositivo:** LG V50 ThinQ (`flashlmdd`, SM8150)
**ROM:** LineageOS 24.0 (Android 17)
**Kernel:** `4.14.357-openela-PityKernel+`
**Root incluido:** KernelSU-Next (UAPI 6)

Esta guía es para usuarios que van a **flashear el ZIP** desde recovery. Si vienes de
una versión anterior de PityKernel o de Kitsune/Magisk, lee primero la sección
[Antes de empezar](#antes-de-empezar).

---

## Antes de empezar

### Requisitos

- **LG V50 ThinQ `flashlmdd`** con bootloader desbloqueado.
- **LineageOS 24.0 (Android 17)** instalado y arrancando correctamente.
  Esta build del kernel es para esa ROM; no la flashees en Android 16,
  LineageOS 23.2, stock LG u otro modelo.
- PC con **adb** (Android platform-tools) y cable USB que transmita datos.
- Batería por encima del 50 %.
- Una copia de seguridad de tus datos importantes, por si acaso.

### Qué instala el ZIP

El ZIP **no es un AnyKernel3 que reempaqueta el kernel de tu ROM**. Es un
`boot.img` completo (kernel + DTB + ramdisk limpio de LineageOS), con:

- `boot.img` — se escribe en la ranura `boot` activa.
- `ksud` — daemon de KernelSU-Next (UAPI 6), va a `/data/adb/ksud`.
- `99pitykernel.sh` — ajustes de memoria, zram y schedutil; va a
  `/data/adb/service.d/`.
- `KernelSU-Next-manager.apk` — gestor de root (v3.4.2-405, UAPI 6).
- `PityKernelManager.apk` — app de ajustes del kernel (v1.2.0).

No formatea ni reparticiona `dtbo`, `super`, `data` ni `metadata`. Tampoco
desbloquea el bootloader ni instala Magisk.

### KernelSU en vez de Magisk

Este kernel integra **KernelSU-Next**. No uses Magisk ni Kitsune Mask a la vez.
Si vienes de Kitsune/Magisk:

- No reutilices un `boot.img` parchado por Magisk/Kitsune como plantilla.
- Limpia solo los restos de `/data/adb/magisk*`, `/data/adb/.magisk`, `stub.apk`,
  etc. **sin tocar** `/data/adb/ksu`, `/data/adb/modules`,
  `/data/adb/pitymanager`, `/data/adb/service.d` ni `/data/adb/post-fs-data.d`.
- El script `99pitykernel.sh` ya hace esa limpieza selectiva al arrancar.
- Procedimiento completo: [`KITSUNE_MIGRATION.md`](KITSUNE_MIGRATION.md).

### Aviso importante sobre `/data` cifrado

El ZIP instala `ksud`, `99pitykernel.sh` y los APKs en `/data` **solo si la
recovery puede montar `/data`**. La recovery stock de LineageOS 24.0, con
*metadata encryption* activa, **no puede descifrar `/data`** y no tiene
`vold`/`dmctl`. En ese caso el instalador:

- flashea `boot.img` igualmente,
- guarda el backup del boot en `/tmp` (temporal),
- omite `ksud`, el script y los APKs con un aviso,
- termina con éxito (`status 0`).

Consecuencias:

- Si **ya tenías PityKernel/KernelSU** y `/data/adb/ksud` ya existía, el ZIP
  actualiza el kernel y tu root sigue funcionando.
- Si es tu **primera instalación** y la recovery no monta `/data`, el ZIP deja
  el kernel instalado pero **sin `ksud`**, y KernelSU no podrá arrancar. Para
  una instalación completa necesitas una recovery que monte `/data` (por
  ejemplo, una recovery con soporte de *metadata encryption*) o un método de
  post-instalación. Con la recovery stock y `/data` cifrado, el ZIP solo
  instala el kernel.

También puedes instalar `ksud` y el script a mano **después de arrancar** si ya
tienes root por KernelSU; están las instrucciones en
[Instalación manual de ksud y del script](#instalación-manual-de-ksud-y-del-script).

---

## 1. Descargar y verificar

Descarga de la página de **Releases**:

- `PityKernel-4.14.357-openela-PityKernel+-flashlmdd-LineageOS-24.0-v1.5-@pipecitooficial.zip`
- `PityKernelManager.apk` (1.2.0)
- `KernelSU-Next-manager.apk` (v3.4.2-405, UAPI 6)
- `SHA256SUMS.txt`

Comprueba el SHA-256 del ZIP antes de flashear.

**Linux/macOS:**

```bash
sha256sum 'PityKernel-4.14.357-openela-PityKernel+-flashlmdd-LineageOS-24.0-v1.5-@pipecitooficial.zip'
```

**Windows (PowerShell):**

```powershell
Get-FileHash 'PityKernel-4.14.357-openela-PityKernel+-flashlmdd-LineageOS-24.0-v1.5-@pipecitooficial.zip' -Algorithm SHA256
```

El valor debe coincidir con el de `SHA256SUMS.txt`. Si no coincide, no lo
flashees: vuelve a descargarlo.

El ZIP va firmado con la clave `testkey` de AOSP. La recovery de LineageOS la
acepta como `RSA key 1`. Si usas otra recovery y aparece un aviso de firma,
instala solo si has descargado el archivo de la fuente oficial y el SHA-256
coincide.

---

## 2. Backup del boot actual (recomendado)

El instalador hace su propio backup del boot:

- Si `/data` está montado: `/sdcard/boot_backup-pity-<fecha>.img`.
- Si no: `/sdcard` y `/data/local/tmp` no están disponibles y cae a
  `/tmp/boot_backup-pity-<fecha>.img`, que **se pierde al reiniciar**.

Si tu recovery no monta `/data`, haz un backup desde el PC antes de flashear.
En recovery, con ADB root:

```bash
# Comprueba la ranura activa: _a o _b
adb shell getprop ro.boot.slot_suffix

# Ajusta boot_b / boot_a según el resultado anterior
adb exec-out sh -c 'dd if=/dev/block/by-name/boot_b bs=4096 2>/dev/null' > boot_b_backup.img
```

Guarda `boot_b_backup.img` en el PC. Para restaurarlo más adelante:

```bash
adb push boot_b_backup.img /tmp/
adb shell 'dd if=/tmp/boot_b_backup.img of=/dev/block/by-name/boot_b bs=4096 conv=fsync'
```

O usa fastboot con el `boot.img` de tu ROM:

```bash
fastboot flash boot_b boot.img
```

---

## 3. Flashear el ZIP

### 3.1 Entrar en recovery

Desde LineageOS, activa el menú de reinicio avanzado y elige **Reiniciar en
recovery**, o desde el PC:

```bash
adb reboot recovery
```

### 3.2 Opción A — ADB sideload (recomendada)

En la recovery:

1. Entra en **Apply update**.
2. Elige **Apply from ADB**.
3. En el PC:

```bash
adb sideload 'PityKernel-4.14.357-openela-PityKernel+-flashlmdd-LineageOS-24.0-v1.5-@pipecitooficial.zip'
```

Espera a que ponga **`Install completed with status 0`**. No desconectes el
cable ni apagues el teléfono durante el proceso.

### 3.3 Opción B — Desde el almacenamiento

Copia el ZIP a la memoria interna y, en recovery, entra en **Apply update** →
**Apply from internal storage/sdcard** y selecciónalo. Esta opción solo
funciona si la recovery puede montar `/data`/`/sdcard`. Si no, usa sideload.

### 3.4 Qué verás durante la instalación

- El instalador detecta la ranura activa (`ro.boot.slot_suffix`).
- Intenta montar `/data`.
- Hace backup del boot actual.
- Escribe `boot.img` en la ranura activa y verifica su SHA-256.
- Si `/data` está montado: crea `/data/adb/service.d`, copia `ksud`,
  `99pitykernel.sh` y los APKs a `/sdcard` y `/data/local/tmp`, y deja un
  script `service.d` que instalará los APKs en el siguiente arranque.
- Si `/data` no está montado: muestra `AVISO: /data no se pudo montar ...` y
  omite esos archivos. **El kernel se instala igualmente.**

No elijas "wipe data/factory reset" en recovery. El ZIP no lo necesita.

---

## 4. Primer arranque

1. Reinicia a **system**.
2. Espera a que termine el primer arranque. Puede tardar más de lo normal.
3. Desbloquea el teléfono cuando lo pida.
4. Verifica el kernel:

```bash
adb shell uname -r
# 4.14.357-openela-PityKernel+
```

También puedes verlo en **Ajustes → Acerca del teléfono → Versión del kernel**.

5. Verifica EROFS (necesario para GApps que usen imágenes EROFS):

```bash
adb shell 'cat /proc/filesystems | grep erofs'
# erofs
```

6. Comprueba que los APKs quedaron instalados:

```bash
adb shell pm list packages | grep -E 'ksunext|pitykernel'
# package:com.rifsxd.ksunext
# package:com.pitykernel.manager
```

Si no están, instálalos desde `/sdcard` o `/data/local/tmp`, o desde el PC:

```bash
adb install -r KernelSU-Next-manager.apk
adb install -r PityKernelManager.apk
```

Abre **KernelSU-Next**:

- Debe detectar el kernel y permitir conceder root.
- Concede root a **PityKernelManager** cuando lo pida.
- Si quieres usar `su` desde ADB, concede root a `com.android.shell` o ejecuta
  `su` desde una app/terminal con root.
- Prueba:

```bash
adb shell su -c id
# uid=0(root) ...
```

7. Abre **PityKernelManager**. Solo permite escrituras si `uname -r` contiene
   `PityKernel`; necesita root para cambiar ajustes.

### KernelSU UAPI

Este kernel y el `ksud` incluido usan **UAPI 6**. No actualices
`KernelSU-Next-manager` ni `ksud` a una versión UAPI 7: los módulos y Zygisk
pueden dejar de iniciar. Usa los APKs incluidos en el ZIP.

---

## 5. `99pitykernel.sh` y `service.d`

Si `/data` estaba montado durante el flasheo, el ZIP ya dejó:

```text
/data/adb/service.d/99pitykernel.sh
```

Permisos correctos: propietario `root:root` y modo `755`. KernelSU-Next lo
ejecuta en cada arranque después de `post-fs-data`. Aplica:

- `vm.swappiness=100`
- `vm.watermark_scale_factor=100`
- `vm.page-cluster=2`
- zram en `lz4` (si el nodo lo permite)
- `schedutil.down_rate_limit_us=30000`
- limpieza de restos de Magisk/Kitsune en `/data/adb`

Comprobación con root:

```bash
adb shell su -c 'ls -l /data/adb/service.d/99pitykernel.sh'
adb shell su -c 'dmesg | grep -i pitykernel'
```

Deberías ver líneas como:

```text
pitykernel: memoria: swappiness=100 watermark=100 page-cluster=2 zram=lz4
pitykernel: schedutil: down_rate_limit_us=30000 ...
pitykernel: v1.5: ksu=no dyn_fsync=0 tricluster=7
```

> El `ksu=no` del último log es solo del diagnóstico del script: comprueba
> `/sys/kernel/ksu`, que este kernel no expone. Si `su -c id` funciona,
> KernelSU está activo.

Si el archivo no existe (porque `/data` no se montó durante el flasheo), instálalo
a mano:

```bash
# Extrae 99pitykernel.sh del ZIP en el PC
adb push 99pitykernel.sh /data/local/tmp/
adb shell
su
mkdir -p /data/adb/service.d
cp /data/local/tmp/99pitykernel.sh /data/adb/service.d/
chown 0:0 /data/adb/service.d/99pitykernel.sh
chmod 755 /data/adb/service.d/99pitykernel.sh
```

Reinicia para que se ejecute en el siguiente arranque.

---

## 6. Instalación manual de ksud y del script

Solo aplica si la recovery no montó `/data` y quieres completar la instalación
**después de arrancar**. Necesitas root funcionando (KernelSU ya activo). Si no
tienes `su`, no puedes copiar `ksud` desde aquí: usa una recovery que monte
`/data` o espera a una build con post-instalación.

```bash
# ksud (extraído del ZIP)
adb push ksud /data/local/tmp/
adb shell
su
cp /data/local/tmp/ksud /data/adb/ksud
chown 0:0 /data/adb/ksud
chmod 755 /data/adb/ksud

# Script de ajustes
adb push 99pitykernel.sh /data/local/tmp/
su
mkdir -p /data/adb/service.d
cp /data/local/tmp/99pitykernel.sh /data/adb/service.d/
chown 0:0 /data/adb/service.d/99pitykernel.sh
chmod 755 /data/adb/service.d/99pitykernel.sh
```

Reinicia después. Si acabas de copiar `ksud`, el siguiente arranque debería
iniciar KernelSU; si el teléfono arranca sin generar `/system/bin/su`, revisa
que `/data/adb/ksud` exista y tenga permisos `755`.

---

## 7. Verificación rápida

Con el teléfono arrancado y desbloqueado:

```bash
# Kernel
adb shell uname -r
# 4.14.357-openela-PityKernel+

# EROFS
adb shell 'cat /proc/filesystems | grep erofs'
# erofs

# Root
adb shell su -c id
# uid=0(root)

# Logs de KernelSU y del script
adb shell su -c 'dmesg | grep -E "read init.rc|read_iter_proxy: append|ksud present|pitykernel"'
```

Esperado, entre otras líneas:

```text
KernelSU: read init.rc, comm: init, rc_count: 355, module_rc: 0
KernelSU: read_iter_proxy: append 355
KernelSU: ksud present
pitykernel: memoria: swappiness=100 watermark=100 page-cluster=2 zram=lz4
```

Solo verás `read_iter_proxy`, no `read_proxy`: `init` lee `init.rc` con
`read_iter` en este kernel. Es lo normal.

---

## 8. Problemas comunes

### La recovery no monta `/data`

Es lo esperado en la recovery stock de LineageOS 24.0 con metadata encryption.
No es un fallo del kernel ni del ZIP. El ZIP flashea `boot.img` y omite el resto
con un aviso. No hagas wipe de `/data` para intentar "arreglarlo". Para la
instalación completa usa una recovery que pueda montar `/data` o el método de
instalación manual con root.

### El asistente de GApps se queda en "Preparando el teléfono"

La v1.5 incluye EROFS (`CONFIG_EROFS_FS=y`, XATTR, POSIX ACL, SECURITY y ZIP
LZ4); no incluye LZMA/DEFLATE ni las features de chunks más nuevas. Comprueba
que estás en el kernel v1.5 y que `cat /proc/filesystems | grep erofs` devuelve
`erofs`. Si sigue fallando, reinstala los GApps y captura logs; el problema
puede estar en la imagen o en la integración de GApps, no en el kernel.

### KernelSU no da root / no aparece `su`

Comprueba:

```bash
adb shell su -c 'ls -l /data/adb/ksud'
adb shell su -c 'ls -l /data/adb/service.d/99pitykernel.sh'
```

Si `/data` no se montó durante el flasheo, `ksud` y el script no se instalaron.
Sigue la sección [Instalación manual de ksud y del script](#instalación-manual-de-ksud-y-del-script)
o flashea de nuevo desde una recovery que monte `/data`. Asegúrate de usar el
manager UAPI 6 incluido.

### El script no se ejecuta

- Verifica que `/data/adb/service.d/99pitykernel.sh` exista, sea `root:root` y
  tenga modo `755`.
- Verifica que KernelSU esté activo (`su -c id`).
- Busca `pitykernel` en `dmesg` o `logcat`.
- Si acabas de copiarlo, reinicia: se ejecuta en el próximo arranque.

### El teléfono no arranca (bootloop)

Restaura el boot anterior:

- Si el ZIP pudo montar `/data`: `/sdcard/boot_backup-pity-<fecha>.img`.
- Si no: usa el backup que hiciste desde el PC.
- O flashea el `boot.img` de tu ROM.

No borres `/data` como primer paso. Si no tienes backup del boot, puedes
extraer el `boot.img` de la ROM de LineageOS 24.0 correspondiente.

### Aviso de firma en recovery

El ZIP está firmado con `testkey` de AOSP. Si tu recovery lo acepta, verás
`whole-file signature verified`. Si muestra un aviso, acepta solo si el SHA-256
coincide con `SHA256SUMS.txt` y lo descargaste de la fuente oficial. No
desactives la verificación de firma de forma permanente.

### Actualización de LineageOS (OTA)

Cada OTA de la ROM reemplaza la partición `boot` y quita PityKernel. Después de
actualizar LineageOS, vuelve a flashear el ZIP de PityKernel correspondiente a
tu build. Si cambias de ranura A/B, verifica la ranura activa antes de flashear.

### Magisk/Kitsune

No instales Magisk después de PityKernel. Si tienes restos, limpia solo los
archivos de Magisk/Kitsune; no toques `ksu`, `modules` ni `service.d`. Consulta
[`KITSUNE_MIGRATION.md`](KITSUNE_MIGRATION.md).

---

## 9. Desinstalar / volver a la ROM

1. Restaura el `boot.img` de tu ROM o el backup:
   - Desde recovery: `dd` del backup a `boot` (ver sección 2).
   - Desde fastboot: `fastboot flash boot_b boot.img` (o `boot_a`).
2. Opcional: con root, elimina el script de ajustes:
   ```bash
   adb shell su -c 'rm -f /data/adb/service.d/99pitykernel.sh'
   ```
   Los APKs se pueden desinstalar como cualquier app.
3. Si vuelves a una ROM stock, no conserves `ksud`/`99pitykernel.sh`; no
   afectan si no los ejecuta nadie, pero es más limpio eliminarlos.

---

## 10. Enlaces

- [README del proyecto](../README.md)
- [Migración desde Kitsune/Magisk](KITSUNE_MIGRATION.md)
- [Diagnóstico de HALs del vendor](VENDOR_HAL_DIAGNOSTICS.md)
- [Empaquetado del ZIP](../packaging/README.md)

**Aviso:** flashear software modificado es bajo tu responsabilidad. Haz backup
del boot y de tus datos antes de empezar.
