package com.pitykernel.manager;

/** Presets de PityKernel para LG V50 (flashlmdd). */
public final class Presets {

    public static final int[] NAMES = {
            R.string.preset_saver, R.string.preset_daily, R.string.preset_game
    };
    public static final int[] DESCRIPTIONS = {
            R.string.preset_saver_desc, R.string.preset_daily_desc, R.string.preset_game_desc
    };
    public static final int[] ACCENTS = {0xFF52D98B, 0xFF38BDF8, 0xFFFFB454};

    /* Fuente unica de tuning VM (v1.2) compartida con la UI. */
    public static final int SWAPPINESS_DEFAULT = 100;
    public static final int WATERMARK_DEFAULT = 100;
    public static final int WATERMARK_MAX = 150;
    public static final int PAGE_CLUSTER = 2;

    /* Tamano de fstab.qcom en LineageOS para sm8150; solo si ZRAM quedo sin tamano. */
    private static final String ZRAM_SIZE_DEFAULT = "2147483648";

    private Presets() {
    }

    /**
     * Escribe minimo y/o maximo. El kernel rechaza un minimo mayor que el maximo vigente (y al
     * reves), asi que con los dos valores el minimo va antes y despues del maximo: el primer
     * intento sirve para bajar y el segundo para subir.
     */
    public static String limits(String minNode, String maxNode, Object min, Object max) {
        String lo = min == null ? "" : "echo " + min + " > " + minNode + " 2>/dev/null\n";
        String hi = max == null ? "" : "echo " + max + " > " + maxNode + " 2>/dev/null\n";
        return min == null || max == null ? lo + hi : lo + hi + lo;
    }

    /**
     * Vuelve a crear ZRAM con otro algoritmo. El kernel solo acepta comp_algorithm antes de
     * disksize. El tamano se maneja como texto: 2 GiB no entra en un int de Java ni en la
     * aritmetica de 32 bits de mksh. Solo informa OK si el swap y el algoritmo quedaron activos.
     */
    public static String zramScript(String algo) {
        return "Z=" + Kernel.ZRAM + "\n"
                + "D=/dev/block/zram0\n"
                + "size=$(cat $Z/disksize 2>/dev/null)\n"
                + "case \"$size\" in ''|0) size=" + ZRAM_SIZE_DEFAULT + ";; esac\n"
                + "if grep -q zram0 " + Kernel.SWAPS + "; then\n"
                + "  swapoff $D 2>/dev/null\n"
                + "  if grep -q zram0 " + Kernel.SWAPS + "; then echo PITY_ZRAM_BUSY; exit 0; fi\n"
                + "fi\n"
                + "echo 1 > $Z/reset 2>/dev/null\n"
                + "echo " + algo + " > $Z/comp_algorithm 2>/dev/null\n"
                + "echo $size > $Z/disksize 2>/dev/null\n"
                + "mkswap $D >/dev/null 2>&1\n"
                + "swapon $D 2>/dev/null\n"
                + "if grep -q zram0 " + Kernel.SWAPS + " && grep -qF '[" + algo
                + "]' $Z/comp_algorithm; then echo PITY_ZRAM_OK; fi\n";
    }

    private static void cpu(StringBuilder s, int idx, String min, String max) {
        String p = Kernel.CPU_POLICIES[idx];
        s.append("echo schedutil > ").append(p).append("/scaling_governor 2>/dev/null\n");
        s.append(limits(p + "/scaling_min_freq", p + "/scaling_max_freq", min, max));
    }

    private static void gpu(StringBuilder s, int maxMhz, int minMhz, String governor) {
        s.append(limits(Kernel.GPU + "/min_clock_mhz", Kernel.GPU + "/max_clock_mhz",
                minMhz, maxMhz));
        s.append(limits(Kernel.GPU_DEVFREQ + "/min_freq", Kernel.GPU_DEVFREQ + "/max_freq",
                minMhz * 1000000L, maxMhz * 1000000L));
        s.append("echo ").append(governor).append(" > ").append(Kernel.GPU_DEVFREQ).append("/governor 2>/dev/null\n");
    }

    private static void vm(StringBuilder s, int watermark, int downRate) {
        s.append("echo ").append(SWAPPINESS_DEFAULT).append(" > ").append(Kernel.SWAPPINESS).append(" 2>/dev/null\n");
        s.append("echo ").append(watermark).append(" > ").append(Kernel.WATERMARK).append(" 2>/dev/null\n");
        s.append("echo ").append(PAGE_CLUSTER).append(" > ").append(Kernel.PAGE_CLUSTER).append(" 2>/dev/null\n");
        s.append("echo lz4 > ").append(Kernel.ZRAM).append("/comp_algorithm 2>/dev/null\n");
        for (String p : Kernel.CPU_POLICIES) {
            s.append("echo ").append(downRate).append(" > ").append(p).append("/schedutil/down_rate_limit_us 2>/dev/null\n");
        }
    }

    private static void neutralKcal(StringBuilder s) {
        s.append("echo 256 > ").append(Kernel.KCAL).append("/red 2>/dev/null\n");
        s.append("echo 256 > ").append(Kernel.KCAL).append("/green 2>/dev/null\n");
        s.append("echo 256 > ").append(Kernel.KCAL).append("/blue 2>/dev/null\n");
        s.append("echo 255 > ").append(Kernel.KCAL).append("/sat 2>/dev/null\n");
        s.append("echo 255 > ").append(Kernel.KCAL).append("/val 2>/dev/null\n");
        s.append("echo 255 > ").append(Kernel.KCAL).append("/con 2>/dev/null\n");
    }

    public static String script(int id) {
        StringBuilder s = new StringBuilder();
        switch (id) {
            case 0:
                cpu(s, 0, "576000", "1113600");
                cpu(s, 1, "710400", "1401600");
                cpu(s, 2, "825600", "1497600");
                gpu(s, 345, 257, "msm-adreno-tz");
                vm(s, WATERMARK_DEFAULT, 40000);
                break;
            case 2:
                cpu(s, 0, "576000", "1785600");
                cpu(s, 1, "710400", "2419200");
                cpu(s, 2, "825600", "2841600");
                gpu(s, 675, 427, "performance");
                vm(s, WATERMARK_DEFAULT, 15000);
                break;
            case 1:
            default:
                cpu(s, 0, "576000", "1785600");
                cpu(s, 1, "710400", "2323200");
                cpu(s, 2, "825600", "2419200");
                gpu(s, 675, 257, "msm-adreno-tz");
                vm(s, WATERMARK_DEFAULT, 30000);
                break;
        }
        neutralKcal(s);
        s.append("echo PITY_OK\n");
        return s.toString();
    }

    public static String bootScript(String presetScript) {
        return "#!/system/bin/sh\n"
                + "# PityKernel Manager - preset aplicado al iniciar\n"
                + "# generado por la app; no editar a mano\n"
                + "sleep 25\n"
                + "PRESET=/data/adb/pitymanager/preset.sh\n"
                + "if [ -f \"$PRESET\" ]; then\n"
                + "  # Migracion v1.2: normaliza valores viejos de VM (watermark 200, page-cluster 0)\n"
                + "  if sed "
                + "-e 's#^echo [0-9][0-9]* > /proc/sys/vm/swappiness.*#echo " + SWAPPINESS_DEFAULT + " > /proc/sys/vm/swappiness 2>/dev/null#' "
                + "-e 's#^echo [0-9][0-9]* > /proc/sys/vm/watermark_scale_factor.*#echo " + WATERMARK_DEFAULT + " > /proc/sys/vm/watermark_scale_factor 2>/dev/null#' "
                + "-e 's#^echo [0-9][0-9]* > /proc/sys/vm/page-cluster.*#echo " + PAGE_CLUSTER + " > /proc/sys/vm/page-cluster 2>/dev/null#' "
                + "\"$PRESET\" > \"$PRESET.tmp\" 2>/dev/null; then\n"
                + "    cat \"$PRESET.tmp\" > \"$PRESET\" 2>/dev/null\n"
                + "    rm -f \"$PRESET.tmp\"\n"
                + "  fi\n"
                + "  chmod 755 \"$PRESET\" 2>/dev/null\n"
                + "  sh \"$PRESET\"\n"
                + "fi\n"
                + "# Clamp final: fuente unica de tuning VM v1.2\n"
                + "echo " + SWAPPINESS_DEFAULT + " > /proc/sys/vm/swappiness 2>/dev/null\n"
                + "echo " + WATERMARK_DEFAULT + " > /proc/sys/vm/watermark_scale_factor 2>/dev/null\n"
                + "echo " + PAGE_CLUSTER + " > /proc/sys/vm/page-cluster 2>/dev/null\n";
    }
}
