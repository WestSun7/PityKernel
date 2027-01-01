#!/system/bin/sh
# PityKernel (unofficial fork) - runs as root after boot, from
# /vendor/etc/init/pitykernel-setup.rc. Copies the payload the zip left in
# /vendor to /data and installs the two apps. Does nothing once it has
# finished for this version; retries on the next boot if something failed.
SRC=/vendor/etc/pitykernel
ADB=/data/adb
DIR=$ADB/pitykernel
VER=$(cat "$SRC/version" 2>/dev/null)
STAMP="$DIR/setup-done"
LOG="$DIR/setup.log"
KSUN=com.rifsxd.ksunext

[ -n "$VER" ] || exit 1
[ "$(cat "$STAMP" 2>/dev/null)" = "$VER" ] && exit 0

mkdir -p "$DIR" "$ADB/service.d" || exit 1
exec >"$LOG" 2>&1
echo "== setup $VER $(date)"
OK=1

# KernelSU-Next's userspace. Keep the one the app installed, if any.
if [ ! -s "$ADB/ksud" ]; then
  if cp "$SRC/ksud" "$ADB/ksud.new" && cmp -s "$SRC/ksud" "$ADB/ksud.new"; then
    chmod 755 "$ADB/ksud.new"
    chown 0:0 "$ADB/ksud.new"
    chcon u:object_r:ksu_file:s0 "$ADB/ksud.new"
    mv "$ADB/ksud.new" "$ADB/ksud" && echo "ksud installed" || OK=0
  else
    rm -f "$ADB/ksud.new"; echo "FAILED ksud"; OK=0
  fi
else
  echo "ksud already there"
fi

# Tuning script. A different existing copy is kept outside service.d, where
# nothing runs it.
T="$ADB/service.d/99pitykernel.sh"
if ! cmp -s "$SRC/99pitykernel.sh" "$T"; then
  [ -f "$T" ] && cp "$T" "$DIR/99pitykernel.sh.old"
  if cp "$SRC/99pitykernel.sh" "$T" && cmp -s "$SRC/99pitykernel.sh" "$T"; then
    echo "tuning script installed"
    RUN_TUNING=1
  else
    echo "FAILED tuning script"; OK=0
  fi
fi
chmod 755 "$T"
chown 0:0 "$T"

# Upstream's one-shot installer would put the old apps back.
rm -f "$ADB/service.d/99pitymanager-install.sh"

i=0
while [ "$(getprop sys.user.0.ce_available)" != "true" ] && [ "$i" -lt 600 ]; do
  sleep 1
  i=$((i + 1))
done

install_apk() {
  size=$(stat -c %s "$1") || return 1
  out=$(pm install -r -S "$size" <"$1" 2>&1)
  echo "$1: $out"
  case "$out" in *Success*) return 0 ;; esac
  # A newer copy is already there: fine as it is.
  case "$out" in *VERSION_DOWNGRADE*) return 0 ;; esac
  return 1
}

if pm path "$KSUN" >/dev/null 2>&1; then
  echo "KernelSU-Next already installed; left alone"
else
  install_apk "$SRC/KernelSU-Next-manager.apk" || OK=0
fi
install_apk "$SRC/PityKernelManager.apk" || OK=0

if [ "$OK" = 1 ]; then
  echo "$VER" >"$STAMP"
  echo "done"
else
  echo "something failed; will retry on the next boot"
fi

# service.d has already run for this boot, so apply the tuning now.
[ "$RUN_TUNING" = 1 ] && sh "$T"
exit 0
