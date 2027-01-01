package com.pitykernel.manager;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public class MainActivity extends Activity {

    private static final int[][] CPU_FREQS = {
            {300000, 403200, 499200, 576000, 672000, 768000, 844800, 940800, 1036800,
                    1113600, 1209600, 1305600, 1382400, 1478400, 1555200, 1632000,
                    1708800, 1785600},
            {710400, 825600, 940800, 1056000, 1171200, 1286400, 1401600, 1497600,
                    1612800, 1708800, 1804800, 1920000, 2016000, 2131200, 2227200,
                    2323200, 2419200},
            {825600, 940800, 1056000, 1171200, 1286400, 1401600, 1497600, 1612800,
                    1708800, 1804800, 1920000, 2016000, 2131200, 2227200, 2323200,
                    2419200, 2534400, 2649600, 2745600, 2841600}
    };
    private static final int[] GPU_FREQS = {675, 499, 427, 345, 257};

    private static final String[] THERMAL_KEYS = {
            "cpu-0-0-usr", "cpu-1-7-usr", "gpuss-0-usr", "bms", "pm8150b_tz", "pm8150_tz"
    };

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler h = new Handler(Looper.getMainLooper());

    private FrameLayout content;
    private LinearLayout[] navItems;
    private ImageView[] navIcons;
    private TextView[] navLabels;
    private TextView headerSub;
    private TextView reloadView;
    private View[] screens = new View[4];
    private boolean[] loaded = new boolean[4];

    private int tab = 0;
    private int currentPreset = 1;
    private int bootPreset = -1;
    private boolean root = false;
    private boolean loading = false;
    private boolean refreshing = false;
    private SharedPreferences prefs;

    private TextView stCpu, stGpu, stRam, stZram;
    private TextView homeKernel, homeDevice, homeRoot;
    private TextView homeChip;
    private Switch bootSwitch;
    private TextView bootStatus;
    private LinearLayout nodeStatusBox;

    private final Spinner[] cpuGov = new Spinner[3];
    private final SliderRow[] cpuMin = new SliderRow[3];
    private final SliderRow[] cpuMax = new SliderRow[3];
    private final TextView[] cpuCurrent = new TextView[3];
    private Spinner gpuGov, gpuMaxSpin, gpuMinSpin;
    private TextView gpuInfo;
    private SliderRow swappinessRow, watermarkRow;
    private Spinner zramAlgo;
    private TextView zramInfo;

    private final LinkedHashMap<String, SliderRow> kcal = new LinkedHashMap<>();
    private final Runnable kcalApply = this::writeKcal;
    private TextView kcalStatus;

    private TextView sysInfo, systemBoot;
    private final LinkedHashMap<String, TextView> thermalRows = new LinkedHashMap<>();
    private SliderRow[] downRate = new SliderRow[3];

    /* PityKernel extras */
    private Spinner adrenoBoostSpin;
    private SliderRow cpuBoostMsRow, devfreqBoostFreqRow, devfreqBoostMsRow;
    private Switch dynFsyncSwitch;
    private TextView wlBlockerInfo, triClusterInfo;
    private boolean extrasLoading = false;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("pity", MODE_PRIVATE);
        currentPreset = prefs.getInt("last_preset", 1);
        bootPreset = prefs.getInt("boot_preset", -1);
        buildShell();
        selectTab(savedInstanceState != null ? savedInstanceState.getInt("tab", 0) : 0);
        checkRoot();
        h.postDelayed(ticker, 4000);
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        io.shutdown();
        super.onDestroy();
    }

    // ------------------------------------------------------------------ shell

    private void buildShell() {
        LinearLayout root = Ui.v(this);
        root.setBackgroundColor(Ui.BG);
        root.setFitsSystemWindows(true);

        LinearLayout header = Ui.h(this);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 8));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_logo_mark);
        header.addView(logo, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));

        LinearLayout titles = Ui.v(this);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titlesLp.leftMargin = Ui.dp(this, 12);
        header.addView(titles, titlesLp);
        TextView appName = Ui.tv(this, "PityKernel Manager", 18.5f, Ui.TEXT, true);
        appName.setLetterSpacing(-0.01f);
        headerSub = Ui.tv(this, "LG V50 · flashlmdd", 11.5f, Ui.DIM, false);
        titles.addView(appName);
        titles.addView(headerSub);

        reloadView = Ui.tv(this, "↻", 22, Ui.PRIMARY, true);
        reloadView.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        reloadView.setOnClickListener(v -> {
            loaded[tab] = false;
            if (tab == 0) rebuildNodeStatus();
            showTab(tab);
            Toast.makeText(this, getString(R.string.reloaded), Toast.LENGTH_SHORT).show();
        });
        header.addView(reloadView);
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        View line = new View(this);
        line.setBackgroundColor(Ui.STROKE);
        root.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dp(this, 0.7f))));

        LinearLayout nav = Ui.h(this);
        nav.setBackgroundColor(Ui.SURFACE);
        nav.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        navItems = new LinearLayout[4];
        navIcons = new ImageView[4];
        navLabels = new TextView[4];
        int[] icons = {R.drawable.ic_nav_home, R.drawable.ic_nav_speed,
                R.drawable.ic_nav_display, R.drawable.ic_nav_system};
        String[] names = {getString(R.string.nav_home), getString(R.string.nav_perf),
                getString(R.string.nav_display), getString(R.string.nav_system)};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            LinearLayout item = Ui.v(this);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            ImageView icon = new ImageView(this);
            icon.setImageResource(icons[i]);
            item.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 22), Ui.dp(this, 22)));
            TextView label = Ui.tv(this, names[i], 10.5f, Ui.DIM, true);
            label.setPadding(0, Ui.dp(this, 3), 0, 0);
            item.addView(label);
            item.setOnClickListener(v -> selectTab(idx));
            nav.addView(item, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            navItems[i] = item;
            navIcons[i] = icon;
            navLabels[i] = label;
        }
        root.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        updateNav();
    }

    private void updateNav() {
        for (int i = 0; i < 4; i++) {
            int color = i == tab ? Ui.PRIMARY : Ui.DIM;
            navIcons[i].setColorFilter(color, PorterDuff.Mode.SRC_IN);
            navLabels[i].setTextColor(color);
        }
    }

    private void selectTab(int index) {
        tab = index;
        updateNav();
        showTab(index);
    }

    private void showTab(int index) {
        if (screens[index] == null) {
            switch (index) {
                case 0: screens[index] = buildHome(); break;
                case 1: screens[index] = buildPerf(); break;
                case 2: screens[index] = buildDisplay(); break;
                default: screens[index] = buildSystem(); break;
            }
        }
        content.removeAllViews();
        content.addView(screens[index]);
        if (!loaded[index]) {
            loaded[index] = true;
            switch (index) {
                case 0: refreshHome(); break;
                case 1: refreshPerf(); break;
                case 2: refreshDisplay(); break;
                default: refreshSystem(); break;
            }
        } else if (index == 0) {
            refreshHome();
        } else if (index == 3) {
            refreshSystem();
        }
    }

    private void checkRoot() {
        io.execute(() -> {
            boolean ok = Shell.checkRoot();
            h.post(() -> {
                root = ok;
                rebuildNodeStatus();
                if (homeRoot != null) {
                    homeRoot.setText(ok ? R.string.root_ok : R.string.root_missing);
                    homeRoot.setTextColor(ok ? Ui.OK : Ui.DANGER);
                }
                if (!ok && loaded[0]) {
                    Toast.makeText(this, getString(R.string.root_missing_toast),
                            Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private String presetName(int id) {
        return getString(Presets.NAMES[id]);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (tab == 0) refreshHome();
            if (tab == 3) refreshSystem();
            h.postDelayed(this, 5000);
        }
    };

    // ------------------------------------------------------------- home screen

    private View buildHome() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.v(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 24));
        sv.addView(col);

        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.h(this);
        TextView t = Ui.title(this, getString(R.string.kernel_status));
        row.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        homeChip = Ui.chip(this, getString(R.string.checking), Ui.DIM, Ui.SURFACE2);
        row.addView(homeChip);
        card.addView(row);
        homeKernel = Ui.caption(this, "uname -r: …");
        homeKernel.setPadding(0, Ui.dp(this, 8), 0, 0);
        card.addView(homeKernel);
        homeDevice = Ui.caption(this, "LG V50 ThinQ · flashlmdd");
        homeDevice.setPadding(0, Ui.dp(this, 3), 0, 0);
        card.addView(homeDevice);
        homeRoot = Ui.caption(this, getString(R.string.root_checking));
        homeRoot.setPadding(0, Ui.dp(this, 3), 0, 0);
        card.addView(homeRoot);
        col.addView(card);

        TextView sec = Ui.section(this, getString(R.string.right_now));
        col.addView(sec);
        LinearLayout row1 = Ui.h(this);
        LinearLayout c1 = statCard("CPU", "--");
        stCpu = (TextView) c1.findViewWithTag("value");
        LinearLayout c2 = statCard("GPU", "--");
        stGpu = (TextView) c2.findViewWithTag("value");
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half.rightMargin = Ui.dp(this, 6);
        row1.addView(c1, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half2.leftMargin = Ui.dp(this, 6);
        row1.addView(c2, half2);
        col.addView(row1);
        LinearLayout row2 = Ui.h(this);
        row2.setPadding(0, Ui.dp(this, 12), 0, 0);
        LinearLayout c3 = statCard("RAM", "--");
        stRam = (TextView) c3.findViewWithTag("value");
        LinearLayout c4 = statCard("ZRAM", "--");
        stZram = (TextView) c4.findViewWithTag("value");
        LinearLayout.LayoutParams half3 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half3.rightMargin = Ui.dp(this, 6);
        row2.addView(c3, half3);
        LinearLayout.LayoutParams half4 = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        half4.leftMargin = Ui.dp(this, 6);
        row2.addView(c4, half4);
        col.addView(row2);

        col.addView(Ui.section(this, getString(R.string.presets_title)));
        for (int i = 0; i < Presets.NAMES.length; i++) {
            final int id = i;
            LinearLayout pc = Ui.card(this);
            LinearLayout head = Ui.h(this);
            View dot = new View(this);
            dot.setBackground(Ui.round(Presets.ACCENTS[i], 4, this, 0));
            head.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 8), Ui.dp(this, 8)));
            TextView name = Ui.title(this, presetName(i));
            LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nameLp.leftMargin = Ui.dp(this, 8);
            head.addView(name, nameLp);
            TextView apply = Ui.chipButton(this, getString(R.string.apply), false);
            apply.setOnClickListener(v -> applyPreset(id));
            head.addView(apply);
            pc.addView(head);
            TextView desc = Ui.caption(this, getString(Presets.DESCRIPTIONS[i]));
            desc.setPadding(0, Ui.dp(this, 6), 0, 0);
            pc.addView(desc);
            col.addView(pc);
        }

        LinearLayout boot = Ui.card(this);
        LinearLayout brow = Ui.h(this);
        LinearLayout bcol = Ui.v(this);
        bcol.addView(Ui.tv(this, getString(R.string.apply_on_boot), 14.5f, Ui.TEXT, true));
        bootStatus = Ui.caption(this, getString(R.string.boot_none));
        bcol.addView(bootStatus);
        brow.addView(bcol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bootSwitch = new Switch(this);
        bootSwitch.setChecked(bootPreset >= 0);
        bootSwitch.getThumbDrawable().setTint(Ui.PRIMARY);
        bootSwitch.getTrackDrawable().setTint(0xFF2A3846);
        bootSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (loading) return;
            if (checked) installBoot(currentPreset); else removeBoot();
        });
        brow.addView(bootSwitch);
        boot.addView(brow);
        TextView bootHint = Ui.caption(this,
                getString(R.string.boot_hint));
        bootHint.setPadding(0, Ui.dp(this, 6), 0, 0);
        boot.addView(bootHint);
        col.addView(boot);

        col.addView(Ui.section(this, getString(R.string.nodes_title)));
        LinearLayout nodes = Ui.card(this);
        nodeStatusBox = nodes;
        col.addView(nodes);
        rebuildNodeStatus();
        return sv;
    }

    private LinearLayout statCard(String label, String initial) {
        LinearLayout c = Ui.v(this);
        c.setBackground(Ui.round(Ui.SURFACE, 18, this, Ui.STROKE));
        c.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        TextView l = Ui.tv(this, label, 10.5f, Ui.DIM, true);
        l.setLetterSpacing(0.08f);
        c.addView(l);
        TextView v = Ui.tv(this, initial, 20, Ui.TEXT, true);
        v.setTag("value");
        c.addView(v);
        return c;
    }

    /** Comprueba los nodos con root: SELinux oculta varios (p. ej. zram0) a las apps. */
    private void rebuildNodeStatus() {
        if (nodeStatusBox == null) return;
        final String[][] items = {
                {"KCAL (color)", Kernel.KCAL + "/red"},
                {"KGSL / Adreno 640", Kernel.GPU + "/max_clock_mhz"},
                {"schedutil", Kernel.CPU_POLICIES[0] + "/scaling_governor"},
                {"ZRAM", Kernel.ZRAM + "/comp_algorithm"},
                {getString(R.string.node_thermal), Kernel.THERMAL}
        };
        io.execute(() -> {
            StringBuilder cmd = new StringBuilder();
            for (int i = 0; i < items.length; i++) {
                cmd.append("[ -e ").append(items[i][1]).append(" ] && echo n").append(i)
                        .append("=1 || echo n").append(i).append("=0; ");
            }
            String out = Shell.rootCached() ? Kernel.su(cmd.toString()).out : "";
            // true = existe, false = no existe, null = sin root no se puede saber
            final Boolean[] found = new Boolean[items.length];
            for (int i = 0; i < items.length; i++) {
                if (out.contains("n" + i + "=1") || new java.io.File(items[i][1]).exists()) {
                    found[i] = true;
                } else if (out.contains("n" + i + "=0")) {
                    found[i] = false;
                }
            }
            h.post(() -> showNodeStatus(items, found));
        });
    }

    private void showNodeStatus(String[][] items, Boolean[] found) {
        nodeStatusBox.removeAllViews();
        for (int i = 0; i < items.length; i++) {
            int color = found[i] == null ? Ui.DIM : found[i] ? Ui.OK : Ui.DANGER;
            int label = found[i] == null ? R.string.node_unknown
                    : found[i] ? R.string.node_ok : R.string.node_missing;
            LinearLayout row = Ui.h(this);
            row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            row.addView(Ui.tv(this, "●", 10, color, true));
            TextView name = Ui.tv(this, items[i][0], 13, Ui.TEXT, false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.leftMargin = Ui.dp(this, 8);
            row.addView(name, lp);
            row.addView(Ui.tv(this, getString(label), 12, color, true));
            nodeStatusBox.addView(row);
        }
    }

    private void refreshHome() {
        if (homeKernel == null || refreshing) return;
        refreshing = true;
        io.execute(() -> {
            String rel = Kernel.release();
            Map<String, String> t = Kernel.readThermal();
            Map<String, String> m = Kernel.readMany(
                    Kernel.GPU + "/temp",
                    Kernel.GPU + "/gpu_busy_percentage",
                    "/proc/meminfo",
                    "/proc/swaps",
                    Kernel.GPU + "/clock_mhz");
            h.post(() -> {
                refreshing = false;
                if (homeKernel == null) return;
                boolean compat = rel.contains(Kernel.KERNEL_MARK);
                homeKernel.setText("uname -r: " + rel);
                homeChip.setText(compat ? "PityKernel ✓" : getString(R.string.kernel_incompatible));
                homeChip.setTextColor(compat ? 0xFF06201B : 0xFF2A0A0A);
                homeChip.setBackground(Ui.round(compat ? Ui.PRIMARY : Ui.DANGER,
                        20, this, 0));
                headerSub.setText(compat ? "LG V50 · flashlmdd · PityKernel"
                        : getString(R.string.kernel_unverified));

                double cpuTemp = 0;
                for (Map.Entry<String, String> e : t.entrySet()) {
                    String k = e.getKey();
                    if (k.startsWith("cpu-") && k.endsWith("-usr")) {
                        try {
                            double v = Double.parseDouble(e.getValue().trim());
                            if (v > 1000) v /= 1000.0;
                            if (v > cpuTemp && v < 125) cpuTemp = v;
                        } catch (Throwable ignored) {
                        }
                    }
                }
                stCpu.setText(cpuTemp > 0
                        ? String.format(Locale.US, "%.1f °C", cpuTemp) : "--");
                stGpu.setText(Kernel.fmtTemp(t.get("gpuss-0-usr")));

                String mem = m.getOrDefault("/proc/meminfo", "");
                long total = 0, avail = 0;
                for (String line : mem.split("\n")) {
                    try {
                        if (line.startsWith("MemTotal:")) {
                            total = Long.parseLong(line.replaceAll("[^0-9]", ""));
                        } else if (line.startsWith("MemAvailable:")) {
                            avail = Long.parseLong(line.replaceAll("[^0-9]", ""));
                        }
                    } catch (Throwable ignored) {
                    }
                }
                if (total > 0) {
                    stRam.setText(String.format(Locale.US, "%.1f GB",
                            (total - avail) / 1048576.0));
                } else {
                    stRam.setText("--");
                }

                String swaps = m.getOrDefault("/proc/swaps", "");
                long[] zram = zramSwap(swaps);
                if (zram != null) {
                    // Usado / total: solo "0.0 GB" parece apagado
                    stZram.setText(String.format(Locale.US, "%.1f / %s GB",
                            zram[1] / 1048576.0,
                            String.format(Locale.US, "%.1f", zram[0] / 1048576.0)
                                    .replace(".0", "")));
                    zramInfoSet(zramInfo, zram[1], zram[0]);
                } else {
                    // Sin cabecera no se pudo leer: no afirmar que esta apagada
                    stZram.setText(swaps.startsWith("Filename")
                            ? getString(R.string.off) : "--");
                }
                if (bootStatus != null) {
                    bootStatus.setText(bootPreset >= 0
                            ? getString(R.string.boot_active,
                                    presetName(Math.min(bootPreset, 2)))
                            : getString(R.string.boot_none));
                    bootStatus.setTextColor(bootPreset >= 0 ? Ui.PRIMARY : Ui.DIM);
                }
            });
        });
    }

    /** {tamano, usado} en KB de zram0 segun /proc/swaps, o null si no figura. */
    private static long[] zramSwap(String swaps) {
        for (String line : swaps.split("\n")) {
            String[] p = line.trim().split("\\s+");
            if (p.length >= 5 && p[0].endsWith("zram0")) {
                return new long[]{Kernel.parseLong(p[2], 0), Kernel.parseLong(p[3], 0)};
            }
        }
        return null;
    }

    private void zramInfoSet(TextView tv, long usedKb, long sizeKb) {
        if (tv != null) {
            tv.setText(String.format(Locale.US, getString(R.string.zram_usage),
                    usedKb / 1024.0, sizeKb / 1024.0));
        }
    }

    private void applyPreset(int id) {
        android.util.Log.d("PityKM", "applyPreset id=" + id + " root=" + root);
        if (!root) {
            toast(getString(R.string.need_root_presets));
            checkRoot();
            return;
        }
        currentPreset = id;
        prefs.edit().putInt("last_preset", id).apply();
        toast(getString(R.string.preset_applying, presetName(id)));
        final String script = Presets.script(id);
        io.execute(() -> {
            Shell.Result r = Kernel.runScript(script);
            android.util.Log.d("PityKM", "preset result code=" + r.code + " out=" + r.out);
            h.post(() -> {
                boolean ok = r.out.contains("PITY_OK");
                toast(ok ? getString(R.string.preset_applied, presetName(id))
                        : getString(R.string.preset_error, r.out.trim()));
                loaded[1] = false;
                loaded[2] = false;
                if (bootPreset >= 0) installBoot(id);
                refreshHome();
            });
        });
    }

    private void installBoot(int preset) {
        if (!root) {
            toast(getString(R.string.need_root));
            if (bootSwitch != null) {
                loading = true;
                bootSwitch.setChecked(false);
                loading = false;
            }
            return;
        }
        bootPreset = preset;
        prefs.edit().putInt("boot_preset", preset).apply();
        String service = Presets.bootScript("");
        String script = Presets.script(preset);
        String cmd = "mkdir -p " + Kernel.BOOT_DIR + " /data/adb/service.d && "
                + "cat > " + Kernel.BOOT_DIR + "/preset.sh <<'PKEOF'\n"
                + script + "PKEOF\n"
                + "cat > " + Kernel.BOOT_SCRIPT + " <<'PKEOF'\n"
                + service + "PKEOF\n"
                + "chmod 755 " + Kernel.BOOT_DIR + "/preset.sh " + Kernel.BOOT_SCRIPT
                + "\necho PITY_BOOT_OK";
        io.execute(() -> {
            Shell.Result r = Kernel.su(cmd);
            h.post(() -> {
                boolean ok = r.out.contains("PITY_BOOT_OK");
                toast(ok ? getString(R.string.boot_preset_set, presetName(preset))
                        : getString(R.string.boot_write_failed));
                if (bootStatus != null) {
                    bootStatus.setText(ok ? getString(R.string.boot_active, presetName(preset))
                            : getString(R.string.boot_script_error));
                    bootStatus.setTextColor(ok ? Ui.PRIMARY : Ui.DANGER);
                }
            });
        });
    }

    private void removeBoot() {
        if (!root) return;
        bootPreset = -1;
        prefs.edit().putInt("boot_preset", -1).apply();
        io.execute(() -> {
            Kernel.su("rm -f " + Kernel.BOOT_SCRIPT + " " + Kernel.BOOT_DIR + "/preset.sh");
            h.post(() -> {
                toast(getString(R.string.boot_preset_off));
                if (bootStatus != null) {
                    bootStatus.setText(getString(R.string.boot_none));
                    bootStatus.setTextColor(Ui.DIM);
                }
            });
        });
    }

    // ------------------------------------------------------------- perf screen

    private View buildPerf() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.v(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 24));
        sv.addView(col);

        col.addView(Ui.section(this, "CPU · schedutil"));
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            LinearLayout card = Ui.card(this);
            LinearLayout head = Ui.h(this);
            head.addView(Ui.title(this, "CPU " + (i + 1) + " · " + Kernel.CPU_LABELS[i]),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            cpuCurrent[i] = Ui.tv(this, "--", 12.5f, Ui.PRIMARY, true);
            head.addView(cpuCurrent[i]);
            card.addView(head);

            LinearLayout govRow = Ui.h(this);
            govRow.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
            govRow.addView(Ui.tv(this, getString(R.string.governor), 13, Ui.DIM, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            cpuGov[idx] = spinner(new String[]{"schedutil"}, 0);
            govRow.addView(cpuGov[idx], new LinearLayout.LayoutParams(Ui.dp(this, 170),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(govRow);

            int len = CPU_FREQS[i].length;
            int minIdx = 0, maxIdx = len - 1;
            cpuMin[i] = new SliderRow(getString(R.string.freq_min), len - 1, minIdx,
                    p -> String.format(Locale.US, "%.2f GHz", CPU_FREQS[idx][p] / 1000000.0));
            cpuMax[i] = new SliderRow(getString(R.string.freq_max), len - 1, maxIdx,
                    p -> String.format(Locale.US, "%.2f GHz", CPU_FREQS[idx][p] / 1000000.0));
            cpuMin[idx].onCommit = p -> {
                int m = cpuMax[idx].bar.getProgress();
                if (p > m) {
                    cpuMax[idx].setProgress(p);
                    writeCpuFreq(idx, CPU_FREQS[idx][p], CPU_FREQS[idx][p]);
                } else {
                    writeCpuFreq(idx, CPU_FREQS[idx][p], null);
                }
            };
            cpuMax[idx].onCommit = p -> {
                int mn = cpuMin[idx].bar.getProgress();
                if (p < mn) {
                    cpuMin[idx].setProgress(p);
                    writeCpuFreq(idx, CPU_FREQS[idx][p], CPU_FREQS[idx][p]);
                } else {
                    writeCpuFreq(idx, null, CPU_FREQS[idx][p]);
                }
            };
            card.addView(cpuMin[i].root);
            card.addView(cpuMax[i].root);
            col.addView(card);
        }

        col.addView(Ui.section(this, "GPU · Adreno 640"));
        LinearLayout gpu = Ui.card(this);
        gpuInfo = Ui.tv(this, getString(R.string.reading), 12.5f, Ui.DIM, false);
        gpu.addView(gpuInfo);

        LinearLayout grow = Ui.h(this);
        grow.setPadding(0, Ui.dp(this, 10), 0, 0);
        grow.addView(Ui.tv(this, getString(R.string.governor), 13, Ui.DIM, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        gpuGov = spinner(new String[]{"msm-adreno-tz"}, 0);
        grow.addView(gpuGov, new LinearLayout.LayoutParams(Ui.dp(this, 170),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        gpu.addView(grow);

        LinearLayout mrow = Ui.h(this);
        mrow.setPadding(0, Ui.dp(this, 8), 0, 0);
        mrow.addView(Ui.tv(this, getString(R.string.gpu_freq_max), 13, Ui.DIM, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] gpuNames = new String[GPU_FREQS.length];
        for (int i = 0; i < GPU_FREQS.length; i++) gpuNames[i] = GPU_FREQS[i] + " MHz";
        gpuMaxSpin = spinner(gpuNames, 0);
        mrow.addView(gpuMaxSpin, new LinearLayout.LayoutParams(Ui.dp(this, 130),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        gpu.addView(mrow);

        LinearLayout nrow = Ui.h(this);
        nrow.setPadding(0, Ui.dp(this, 8), 0, 0);
        nrow.addView(Ui.tv(this, getString(R.string.gpu_freq_min), 13, Ui.DIM, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] gpuNamesRev = new String[GPU_FREQS.length];
        for (int i = 0; i < GPU_FREQS.length; i++)
            gpuNamesRev[i] = GPU_FREQS[GPU_FREQS.length - 1 - i] + " MHz";
        gpuMinSpin = spinner(gpuNamesRev, 0);
        nrow.addView(gpuMinSpin, new LinearLayout.LayoutParams(Ui.dp(this, 130),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        gpu.addView(nrow);

        TextView force = Ui.button(this, getString(R.string.gpu_force), true);
        force.setOnClickListener(v -> {
            if (!root) { toast(getString(R.string.need_root)); return; }
            io.execute(() -> {
                Shell.Result r = Kernel.su(
                        "echo 675 > " + Kernel.GPU + "/max_clock_mhz; "
                                + "echo 675000000 > " + Kernel.GPU_DEVFREQ + "/max_freq; "
                                + "echo now=$(cat " + Kernel.GPU + "/max_clock_mhz)");
                h.post(() -> {
                    toast(r.out.contains("now=675") ? getString(R.string.gpu_forced) : getString(R.string.gpu_force_failed));
                    gpuMaxSpin.setSelection(0);
                    refreshPerf();
                });
            });
        });
        LinearLayout.LayoutParams forceLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        forceLp.topMargin = Ui.dp(this, 12);
        gpu.addView(force, forceLp);
        col.addView(gpu);

        col.addView(Ui.section(this, getString(R.string.memory_title)));
        LinearLayout mem = Ui.card(this);
        swappinessRow = new SliderRow("Swappiness",
                Presets.SWAPPINESS_DEFAULT, Presets.SWAPPINESS_DEFAULT, p -> p + " %");
        swappinessRow.onCommit = p -> {
            if (root) Kernel.write(Kernel.SWAPPINESS, p);
        };
        mem.addView(swappinessRow.root);
        watermarkRow = new SliderRow("Watermark scale factor",
                Presets.WATERMARK_MAX, Presets.WATERMARK_DEFAULT, p -> String.valueOf(p));
        watermarkRow.onCommit = p -> {
            if (root) Kernel.write(Kernel.WATERMARK, p);
        };
        mem.addView(watermarkRow.root);

        LinearLayout zrow = Ui.h(this);
        zrow.setPadding(0, Ui.dp(this, 8), 0, 0);
        zrow.addView(Ui.tv(this, getString(R.string.zram_compression), 13, Ui.DIM, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        zramAlgo = spinner(new String[]{"lz4"}, 0);
        zrow.addView(zramAlgo, new LinearLayout.LayoutParams(Ui.dp(this, 140),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        mem.addView(zrow);
        zramInfo = Ui.caption(this, getString(R.string.zram_reading));
        zramInfo.setPadding(0, Ui.dp(this, 8), 0, 0);
        mem.addView(zramInfo);
        TextView reset = Ui.button(this, getString(R.string.zram_restart_button), false);
        LinearLayout.LayoutParams resetLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resetLp.topMargin = Ui.dp(this, 12);
        mem.addView(reset, resetLp);
        reset.setOnClickListener(v -> confirmZram());
        col.addView(mem);

        TextView hint = Ui.caption(this,
                getString(R.string.perf_hint));
        hint.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        col.addView(hint);
        return sv;
    }

    private void writeCpuFreq(int idx, Integer min, Integer max) {
        if (!root) { toast(getString(R.string.need_root)); return; }
        final String cmd = Presets.limits(Kernel.CPU_POLICIES[idx] + "/scaling_min_freq",
                Kernel.CPU_POLICIES[idx] + "/scaling_max_freq", min, max);
        io.execute(() -> Kernel.su(cmd));
    }

    private void refreshPerf() {
        io.execute(() -> {
            List<String> paths = new ArrayList<>();
            for (String p : Kernel.CPU_POLICIES) {
                paths.add(p + "/scaling_governor");
                paths.add(p + "/scaling_available_governors");
                paths.add(p + "/scaling_min_freq");
                paths.add(p + "/scaling_max_freq");
                paths.add(p + "/scaling_cur_freq");
                paths.add(p + "/schedutil/down_rate_limit_us");
            }
            paths.add(Kernel.GPU + "/max_clock_mhz");
            paths.add(Kernel.GPU + "/min_clock_mhz");
            paths.add(Kernel.GPU + "/clock_mhz");
            paths.add(Kernel.GPU + "/gpu_busy_percentage");
            paths.add(Kernel.GPU + "/temp");
            paths.add(Kernel.GPU + "/num_pwrlevels");
            paths.add(Kernel.GPU + "/gpu_model");
            paths.add(Kernel.GPU_DEVFREQ + "/governor");
            paths.add(Kernel.GPU_DEVFREQ + "/available_governors");
            paths.add(Kernel.SWAPPINESS);
            paths.add(Kernel.WATERMARK);
            paths.add(Kernel.ZRAM + "/comp_algorithm");
            paths.add("/proc/swaps");
            Map<String, String> m = Kernel.readMany(paths.toArray(new String[0]));
            h.post(() -> populatePerf(m));
        });
    }

    private void populatePerf(Map<String, String> m) {
        loading = true;
        for (int i = 0; i < 3; i++) {
            String base = Kernel.CPU_POLICIES[i];
            String gov = m.getOrDefault(base + "/scaling_governor", "schedutil").trim();
            String[] govs = m.getOrDefault(base + "/scaling_available_governors", "schedutil")
                    .trim().split("\\s+");
            Spinner sp = cpuGov[i];
            if (sp != null) {
                setSpinner(sp, govs, gov);
                final int policy = i;
                final int[] last = {sp.getSelectedItemPosition()};
                sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                        String g = (String) p.getItemAtPosition(pos);
                        if (g == null || pos == last[0]) return;
                        last[0] = pos;
                        if (!root) { toast(getString(R.string.need_root)); return; }
                        io.execute(() -> Kernel.su("echo " + g + " > "
                                + Kernel.CPU_POLICIES[policy] + "/scaling_governor"));
                        toast("CPU " + (policy + 1) + ": " + g);
                    }
                    @Override public void onNothingSelected(AdapterView<?> p) { }
                });
            }
            cpuMin[i].setProgress(nearest(CPU_FREQS[i],
                    Kernel.parseInt(m.get(base + "/scaling_min_freq"), CPU_FREQS[i][0])));
            cpuMax[i].setProgress(nearest(CPU_FREQS[i],
                    Kernel.parseInt(m.get(base + "/scaling_max_freq"),
                            CPU_FREQS[i][CPU_FREQS[i].length - 1])));
            cpuCurrent[i].setText(Kernel.fmtGhz(m.getOrDefault(base + "/scaling_cur_freq", "")));

            int dr = Kernel.parseInt(m.get(base + "/schedutil/down_rate_limit_us"), 30000);
            if (downRate[i] != null) downRate[i].setProgress(Math.min(100000, dr));
        }

        setSpinner(gpuGov,
                m.getOrDefault(Kernel.GPU_DEVFREQ + "/available_governors", "msm-adreno-tz")
                        .trim().split("\\s+"),
                m.getOrDefault(Kernel.GPU_DEVFREQ + "/governor", "msm-adreno-tz").trim());
        int maxMhz = Kernel.parseInt(m.get(Kernel.GPU + "/max_clock_mhz"), 675);
        int minMhz = Kernel.parseInt(m.get(Kernel.GPU + "/min_clock_mhz"), 257);
        gpuMaxSpin.setSelection(nearest(GPU_FREQS, maxMhz));
        int minIdx = GPU_FREQS.length - 1 - nearest(GPU_FREQS, minMhz);
        gpuMinSpin.setSelection(Math.max(0, Math.min(GPU_FREQS.length - 1, minIdx)));
        // El kernel ya devuelve "24 %"
        String gpuBusy = m.getOrDefault(Kernel.GPU + "/gpu_busy_percentage", "")
                .replace("%", "").trim();
        gpuInfo.setText(String.format(Locale.US,
                "%s · %s MHz · %s%% · %s",
                m.getOrDefault(Kernel.GPU + "/gpu_model", "Adreno").trim(),
                m.getOrDefault(Kernel.GPU + "/clock_mhz", "--").trim(),
                gpuBusy.isEmpty() ? "--" : gpuBusy,
                Kernel.fmtTemp(m.get(Kernel.GPU + "/temp"))));
        swappinessRow.setProgress(Kernel.parseInt(m.get(Kernel.SWAPPINESS),
                Presets.SWAPPINESS_DEFAULT));
        watermarkRow.setProgress(Math.min(Presets.WATERMARK_MAX,
                Kernel.parseInt(m.get(Kernel.WATERMARK), Presets.WATERMARK_DEFAULT)));

        String algos = m.getOrDefault(Kernel.ZRAM + "/comp_algorithm", "lz4");
        String[] list = algos.replace("[", "").replace("]", "").trim().split("\\s+");
        String cur = "lz4";
        java.util.regex.Matcher mt = java.util.regex.Pattern.compile("\\[([^]]+)]")
                .matcher(algos);
        if (mt.find()) cur = mt.group(1);
        setSpinner(zramAlgo, list, cur);
        String swaps = m.getOrDefault("/proc/swaps", "");
        long[] zram = zramSwap(swaps);
        if (zram != null) zramInfoSet(zramInfo, zram[1], zram[0]);
        loading = false;

        if (gpuGov != null) {
            final int[] last = {gpuGov.getSelectedItemPosition()};
            gpuGov.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    String g = (String) p.getItemAtPosition(pos);
                    if (g == null || pos == last[0]) return;
                    last[0] = pos;
                    if (!root) { toast(getString(R.string.need_root)); return; }
                    io.execute(() -> Kernel.su("echo " + g + " > "
                            + Kernel.GPU_DEVFREQ + "/governor"));
                    toast(getString(R.string.gpu_governor_set, g));
                }
                @Override public void onNothingSelected(AdapterView<?> p) { }
            });
        }
        if (gpuMaxSpin != null) {
            final int[] last = {gpuMaxSpin.getSelectedItemPosition()};
            gpuMaxSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    int mhz = GPU_FREQS[pos];
                    if (pos == last[0]) return;
                    last[0] = pos;
                    if (!root) { toast(getString(R.string.need_root)); return; }
                    io.execute(() -> Kernel.su("echo " + mhz + " > " + Kernel.GPU
                            + "/max_clock_mhz; echo " + (mhz * 1000000L) + " > "
                            + Kernel.GPU_DEVFREQ + "/max_freq"));
                    toast(getString(R.string.gpu_max_set, mhz));
                }
                @Override public void onNothingSelected(AdapterView<?> p) { }
            });
        }
        if (gpuMinSpin != null) {
            final int[] last = {gpuMinSpin.getSelectedItemPosition()};
            gpuMinSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                    int mhz = GPU_FREQS[GPU_FREQS.length - 1 - pos];
                    if (pos == last[0]) return;
                    last[0] = pos;
                    if (!root) { toast(getString(R.string.need_root)); return; }
                    io.execute(() -> Kernel.su("echo " + mhz + " > " + Kernel.GPU
                            + "/min_clock_mhz; echo " + (mhz * 1000000L) + " > "
                            + Kernel.GPU_DEVFREQ + "/min_freq"));
                    toast(getString(R.string.gpu_min_set, mhz));
                }
                @Override public void onNothingSelected(AdapterView<?> p) { }
            });
        }
    }

    private void confirmZram() {
        if (!root) { toast(getString(R.string.need_root)); return; }
        String algo = (String) zramAlgo.getSelectedItem();
        new AlertDialog.Builder(this)
                .setTitle(getString(R.string.zram_restart_title))
                .setMessage(getString(R.string.zram_restart_message, algo))
                .setNegativeButton(getString(R.string.cancel), null)
                .setPositiveButton(getString(R.string.restart), (d, w) -> {
                    final String cmd = Presets.zramScript(algo);
                    io.execute(() -> {
                        Shell.Result r = Kernel.su(cmd);
                        h.post(() -> {
                            toast(r.out.contains("PITY_ZRAM_OK")
                                    ? getString(R.string.zram_ready, algo)
                                    : getString(r.out.contains("PITY_ZRAM_BUSY")
                                            ? R.string.zram_busy : R.string.zram_failed));
                            refreshPerf();
                        });
                    });
                }).show();
    }

    // ---------------------------------------------------------- display screen

    private View buildDisplay() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.v(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 24));
        sv.addView(col);

        LinearLayout intro = Ui.card(this);
        intro.addView(Ui.title(this, getString(R.string.kcal_title)));
        TextView sub = Ui.caption(this,
                getString(R.string.kcal_intro));
        sub.setPadding(0, Ui.dp(this, 6), 0, 0);
        intro.addView(sub);
        col.addView(intro);

        LinearLayout rgb = Ui.card(this);
        rgb.addView(Ui.title(this, getString(R.string.channels)));
        kcal.put("red", new SliderRow(getString(R.string.red), 2047, 256, String::valueOf));
        kcal.put("green", new SliderRow(getString(R.string.green), 2047, 256, String::valueOf));
        kcal.put("blue", new SliderRow(getString(R.string.blue), 2047, 256, String::valueOf));
        for (SliderRow r : kcal.values()) {
            r.onChange = v -> scheduleKcal();
            rgb.addView(r.root);
        }
        col.addView(rgb);

        LinearLayout tone = Ui.card(this);
        tone.addView(Ui.title(this, getString(R.string.tone)));
        kcal.put("sat", new SliderRow(getString(R.string.saturation), 511, 255, String::valueOf));
        kcal.put("val", new SliderRow(getString(R.string.value), 511, 255, String::valueOf));
        kcal.put("con", new SliderRow(getString(R.string.contrast), 511, 255, String::valueOf));
        for (String k : new String[]{"sat", "val", "con"}) {
            SliderRow r = kcal.get(k);
            r.onChange = v -> scheduleKcal();
            tone.addView(r.root);
        }
        col.addView(tone);

        LinearLayout presets = Ui.card(this);
        presets.addView(Ui.title(this, getString(R.string.moods)));
        LinearLayout chips = Ui.h(this);
        chips.setPadding(0, Ui.dp(this, 8), 0, 0);
        String[][] defs = {
                {getString(R.string.mood_neutral), "256,256,256,255,255,255"},
                {getString(R.string.mood_warm), "300,250,220,270,255,260"},
                {getString(R.string.mood_cool), "220,250,300,260,255,255"},
                {getString(R.string.mood_vivid), "270,256,250,300,280,270"}
        };
        for (String[] d : defs) {
            TextView b = Ui.chipButton(this, d[0], false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.rightMargin = Ui.dp(this, 6);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> applyKcalPreset(d[1]));
            chips.addView(b);
        }
        presets.addView(chips);
        kcalStatus = Ui.caption(this, getString(R.string.kcal_waiting));
        kcalStatus.setPadding(0, Ui.dp(this, 10), 0, 0);
        presets.addView(kcalStatus);
        TextView reset = Ui.button(this, getString(R.string.kcal_reset), false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 10);
        presets.addView(reset, rlp);
        reset.setOnClickListener(v -> applyKcalPreset("256,256,256,255,255,255"));
        col.addView(presets);

        TextView note = Ui.caption(this,
                getString(R.string.kcal_note));
        note.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        col.addView(note);
        return sv;
    }

    private void scheduleKcal() {
        h.removeCallbacks(kcalApply);
        h.postDelayed(kcalApply, 250);
    }

    private void writeKcal() {
        if (!root) {
            if (kcalStatus != null) {
                kcalStatus.setText(getString(R.string.kcal_no_root));
                kcalStatus.setTextColor(Ui.DANGER);
            }
            return;
        }
        String red = String.valueOf(kcal.get("red").bar.getProgress());
        String green = String.valueOf(kcal.get("green").bar.getProgress());
        String blue = String.valueOf(kcal.get("blue").bar.getProgress());
        String sat = String.valueOf(kcal.get("sat").bar.getProgress());
        String val = String.valueOf(kcal.get("val").bar.getProgress());
        String con = String.valueOf(kcal.get("con").bar.getProgress());
        String cmd = "echo " + red + " > " + Kernel.KCAL + "/red; "
                + "echo " + green + " > " + Kernel.KCAL + "/green; "
                + "echo " + blue + " > " + Kernel.KCAL + "/blue; "
                + "echo " + sat + " > " + Kernel.KCAL + "/sat; "
                + "echo " + val + " > " + Kernel.KCAL + "/val; "
                + "echo " + con + " > " + Kernel.KCAL + "/con; echo PITY_KCAL_OK";
        io.execute(() -> {
            Shell.Result r = Kernel.su(cmd);
            h.post(() -> {
                if (kcalStatus != null) {
                    boolean ok = r.out.contains("PITY_KCAL_OK");
                    kcalStatus.setText(ok ? getString(R.string.kcal_applied,
                            "R" + red + " G" + green + " B" + blue
                                    + " · S" + sat + " V" + val + " C" + con)
                            : getString(R.string.kcal_unavailable));
                    kcalStatus.setTextColor(ok ? Ui.OK : Ui.DANGER);
                }
            });
        });
    }

    private void applyKcalPreset(String csv) {
        String[] p = csv.split(",");
        String[] keys = {"red", "green", "blue", "sat", "val", "con"};
        loading = true;
        for (int i = 0; i < keys.length; i++) {
            SliderRow r = kcal.get(keys[i]);
            if (r != null) r.setProgress(Integer.parseInt(p[i]));
        }
        loading = false;
        writeKcal();
    }

    private void refreshDisplay() {
        io.execute(() -> {
            Map<String, String> m = Kernel.readMany(
                    Kernel.KCAL + "/red", Kernel.KCAL + "/green", Kernel.KCAL + "/blue",
                    Kernel.KCAL + "/sat", Kernel.KCAL + "/val", Kernel.KCAL + "/con");
            h.post(() -> {
                loading = true;
                int[] defs = {256, 256, 256, 255, 255, 255};
                String[] keys = {"red", "green", "blue", "sat", "val", "con"};
                for (int i = 0; i < keys.length; i++) {
                    SliderRow r = kcal.get(keys[i]);
                    if (r != null) r.setProgress(Kernel.parseInt(
                            m.get(Kernel.KCAL + "/" + keys[i]), defs[i]));
                }
                loading = false;
            });
        });
    }

    // ----------------------------------------------------------- system screen

    private View buildSystem() {
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        LinearLayout col = Ui.v(this);
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 24));
        sv.addView(col);

        LinearLayout info = Ui.card(this);
        info.addView(Ui.title(this, getString(R.string.device_kernel)));
        sysInfo = Ui.tv(this, getString(R.string.reading), 12.5f, Ui.DIM, false);
        sysInfo.setPadding(0, Ui.dp(this, 6), 0, 0);
        info.addView(sysInfo);
        col.addView(info);

        col.addView(Ui.section(this, getString(R.string.thermal_sensors)));
        LinearLayout therm = Ui.card(this);
        for (String key : THERMAL_KEYS) {
            LinearLayout row = Ui.h(this);
            row.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
            row.addView(Ui.tv(this, key, 13, Ui.TEXT, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView v = Ui.tv(this, "--", 13, Ui.PRIMARY, true);
            thermalRows.put(key, v);
            row.addView(v);
            therm.addView(row);
        }
        col.addView(therm);

        col.addView(Ui.section(this, getString(R.string.schedutil_tuning)));
        LinearLayout tune = Ui.card(this);
        TextView desc = Ui.caption(this,
                getString(R.string.down_rate_desc));
        tune.addView(desc);
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            downRate[i] = new SliderRow(getString(R.string.down_rate_label, i + 1), 100000, 30000,
                    p -> p + " µs");
            downRate[i].onCommit = p -> {
                if (!root) { toast(getString(R.string.need_root)); return; }
                io.execute(() -> Kernel.su("echo " + p + " > "
                        + Kernel.CPU_POLICIES[idx] + "/schedutil/down_rate_limit_us"));
            };
            tune.addView(downRate[i].root);
        }
        col.addView(tune);

        col.addView(Ui.section(this, getString(R.string.extras_title)));
        buildExtras(col);

        LinearLayout boot = Ui.card(this);
        LinearLayout brow = Ui.h(this);
        LinearLayout bcol = Ui.v(this);
        bcol.addView(Ui.tv(this, getString(R.string.boot_script), 14.5f, Ui.TEXT, true));
        systemBoot = Ui.caption(this, "—");
        bcol.addView(systemBoot);
        brow.addView(bcol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(bootPreset >= 0);
        sw.getThumbDrawable().setTint(Ui.PRIMARY);
        sw.getTrackDrawable().setTint(0xFF2A3846);
        sw.setOnCheckedChangeListener((b, checked) -> {
            if (loading) return;
            if (checked) installBoot(currentPreset); else removeBoot();
        });
        brow.addView(sw);
        boot.addView(brow);
        col.addView(boot);

        col.addView(buildLanguage());

        LinearLayout about = Ui.card(this);
        about.addView(Ui.title(this, getString(R.string.about)));
        TextView a = Ui.caption(this,
                getString(R.string.about_text));
        a.setPadding(0, Ui.dp(this, 6), 0, 0);
        about.addView(a);
        col.addView(about);

        TextView reboot = Ui.button(this, getString(R.string.reboot), false);
        reboot.setTextColor(Ui.DANGER);
        reboot.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(getString(R.string.reboot))
                .setItems(new String[]{getString(R.string.reboot_system),
                        getString(R.string.reboot_recovery)}, (d, which) -> {
                    if (!root) { toast(getString(R.string.need_root)); return; }
                    io.execute(() -> Kernel.su(which == 0
                            ? "svc power reboot" : "reboot recovery"));
                }).show());
        col.addView(reboot);
        return sv;
    }

    // --------------------------------------------------------------- language

    private View buildLanguage() {
        LinearLayout card = Ui.card(this);
        LinearLayout row = Ui.h(this);
        row.addView(Ui.tv(this, getString(R.string.language), 14.5f, Ui.TEXT, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String[] names = Lang.NAMES.clone();
        names[0] = getString(R.string.language_auto);
        final int current = Lang.index(this);
        Spinner sp = spinner(names, current);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (pos == current) return;
                Lang.save(MainActivity.this, pos);
                // Detras de lo que haya en cola: no cortar un comando de root a medias.
                io.execute(() -> h.post(MainActivity.this::recreate));
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        row.addView(sp, new LinearLayout.LayoutParams(Ui.dp(this, 190),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(row);
        return card;
    }

    // ------------------------------------------------------- pitykernel extras

    private void buildExtras(LinearLayout col) {
        // GPU / CPU boosts
        LinearLayout boost = Ui.card(this);
        boost.addView(Ui.title(this, getString(R.string.boosts)));

        LinearLayout ar = Ui.h(this);
        ar.setPadding(0, Ui.dp(this, 8), 0, 0);
        ar.addView(Ui.tv(this, "Adrenoboost", 13, Ui.DIM, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        adrenoBoostSpin = spinner(new String[]{getString(R.string.adrenoboost_free), "1", "2", "3"}, 0);
        adrenoBoostSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (extrasLoading || !root) return;
                Kernel.write(Kernel.ADRENOBOOST, pos);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        ar.addView(adrenoBoostSpin, new LinearLayout.LayoutParams(Ui.dp(this, 130),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        boost.addView(ar);

        cpuBoostMsRow = new SliderRow(getString(R.string.cpu_boost_duration), 500, 0, p -> p + " ms");
        cpuBoostMsRow.onCommit = p -> { if (root) Kernel.write(Kernel.CPU_BOOST_MS, p); };
        boost.addView(cpuBoostMsRow.root);

        TextView cpuBoostBtn = Ui.button(this, getString(R.string.cpu_boost_enable), false);
        LinearLayout.LayoutParams cblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cblp.topMargin = Ui.dp(this, 10);
        boost.addView(cpuBoostBtn, cblp);
        cpuBoostBtn.setOnClickListener(v -> {
            if (!root) { toast(getString(R.string.need_root)); return; }
            io.execute(() -> Kernel.su("echo '0:1209600 1:1209600 2:1209600 3:1209600 "
                    + "4:1804800 5:1804800 6:1804800 7:2419200' > " + Kernel.CPU_BOOST_FREQ));
            toast(getString(R.string.cpu_boost_set));
        });

        devfreqBoostFreqRow = new SliderRow(getString(R.string.gpu_boost_floor), 675, 499,
                p -> p == 0 ? getString(R.string.off) : p + " MHz");
        devfreqBoostFreqRow.onCommit = p -> {
            if (root) Kernel.write(Kernel.DEVFREQ_BOOST_FREQ, (long) p * 1000000L);
        };
        boost.addView(devfreqBoostFreqRow.root);

        devfreqBoostMsRow = new SliderRow(getString(R.string.gpu_boost_duration), 500, 80,
                p -> p + " ms");
        devfreqBoostMsRow.onCommit = p -> { if (root) Kernel.write(Kernel.DEVFREQ_BOOST_MS, p); };
        boost.addView(devfreqBoostMsRow.root);
        col.addView(boost);

        // Wakelock blocker
        LinearLayout wl = Ui.card(this);
        wl.addView(Ui.title(this, "Wakelock Blocker v1.1.0"));
        wlBlockerInfo = Ui.caption(this, getString(R.string.reading));
        wlBlockerInfo.setPadding(0, Ui.dp(this, 6), 0, 0);
        wl.addView(wlBlockerInfo);
        LinearLayout wlRow = Ui.h(this);
        wlRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        TextView wlSoft = Ui.chipButton(this, getString(R.string.wl_block_wifi), false);
        wlSoft.setOnClickListener(v -> writeWl("wlan_pno_wl;wlan_extscan_wl"));
        TextView wlClear = Ui.chipButton(this, getString(R.string.wl_block_none), false);
        wlClear.setOnClickListener(v -> writeWl("none"));
        LinearLayout.LayoutParams gap = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gap.rightMargin = Ui.dp(this, 8);
        wlRow.addView(wlSoft, gap);
        wlRow.addView(wlClear);
        wl.addView(wlRow);
        col.addView(wl);

        // Dynamic fsync
        LinearLayout fs = Ui.card(this);
        LinearLayout fr = Ui.h(this);
        LinearLayout fc = Ui.v(this);
        fc.addView(Ui.tv(this, "Dynamic Fsync", 14.5f, Ui.TEXT, true));
        fc.addView(Ui.caption(this, getString(R.string.dyn_fsync_desc)));
        fr.addView(fc, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        dynFsyncSwitch = new Switch(this);
        dynFsyncSwitch.getThumbDrawable().setTint(Ui.PRIMARY);
        dynFsyncSwitch.getTrackDrawable().setTint(0xFF2A3846);
        dynFsyncSwitch.setOnCheckedChangeListener((b, checked) -> {
            if (extrasLoading || !root) return;
            Kernel.write(Kernel.DYN_FSYNC, checked ? 1 : 0);
        });
        fr.addView(dynFsyncSwitch);
        fs.addView(fr);
        col.addView(fs);

        // Tri-cluster
        LinearLayout tri = Ui.card(this);
        tri.addView(Ui.title(this, "Tri-cluster · cpumasks"));
        triClusterInfo = Ui.caption(this, getString(R.string.reading));
        triClusterInfo.setPadding(0, Ui.dp(this, 6), 0, 0);
        tri.addView(triClusterInfo);
        TextView pin = Ui.button(this, getString(R.string.pin_threads), false);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(this, 10);
        tri.addView(pin, plp);
        pin.setOnClickListener(v -> {
            if (!root) { toast(getString(R.string.need_root)); return; }
            io.execute(() -> Kernel.write(Kernel.TRI_AFFINITY, 1));
            toast(getString(R.string.pin_threads_done));
        });
        col.addView(tri);
    }

    private void writeWl(String list) {
        if (!root) { toast(getString(R.string.need_root)); return; }
        io.execute(() -> Kernel.su("echo '" + list + "' > " + Kernel.WL_BLOCKER));
        h.postDelayed(this::refreshSystem, 400);
        toast(getString(R.string.wl_updated));
    }

    private void refreshExtras(Map<String, String> m) {
        String wl = m.get(Kernel.WL_BLOCKER);
        if (wlBlockerInfo != null) {
            wlBlockerInfo.setText(getString(R.string.wl_info,
                    wl == null || wl.trim().isEmpty() || wl.trim().equals("none")
                            ? getString(R.string.wl_none) : wl.trim(),
                    m.getOrDefault(Kernel.WL_BLOCKER_VERSION, "—")));
        }
        String little = m.getOrDefault(Kernel.TRI_LITTLE, "—");
        String big = m.getOrDefault(Kernel.TRI_BIG, "—");
        String prime = m.getOrDefault(Kernel.TRI_PRIME, "—");
        if (triClusterInfo != null) {
            triClusterInfo.setText("LITTLE: " + little + "\nbig: " + big
                    + "\nPrime: " + prime);
        }
        extrasLoading = true;
        if (adrenoBoostSpin != null) {
            int a = Kernel.parseInt(m.get(Kernel.ADRENOBOOST), 0);
            adrenoBoostSpin.setSelection(Math.max(0, Math.min(3, a)), false);
        }
        if (cpuBoostMsRow != null)
            cpuBoostMsRow.setProgress(Kernel.parseInt(m.get(Kernel.CPU_BOOST_MS), 0));
        if (devfreqBoostFreqRow != null)
            devfreqBoostFreqRow.setProgress(Math.min(675,
                    Kernel.parseInt(m.get(Kernel.DEVFREQ_BOOST_FREQ), 499200000) / 1000000));
        if (devfreqBoostMsRow != null)
            devfreqBoostMsRow.setProgress(Kernel.parseInt(m.get(Kernel.DEVFREQ_BOOST_MS), 80));
        if (dynFsyncSwitch != null)
            dynFsyncSwitch.setChecked(Kernel.parseInt(m.get(Kernel.DYN_FSYNC), 0) == 1);
        extrasLoading = false;
    }

    private void refreshSystem() {
        io.execute(() -> {
            Map<String, String> t = Kernel.readThermal();
            List<String> paths = new ArrayList<>();
            for (String p : Kernel.CPU_POLICIES) paths.add(p + "/schedutil/down_rate_limit_us");
            paths.add(Kernel.ADRENOBOOST);
            paths.add(Kernel.CPU_BOOST_MS);
            paths.add(Kernel.DEVFREQ_BOOST_FREQ);
            paths.add(Kernel.DEVFREQ_BOOST_MS);
            paths.add(Kernel.WL_BLOCKER);
            paths.add(Kernel.WL_BLOCKER_VERSION);
            paths.add(Kernel.DYN_FSYNC);
            paths.add(Kernel.TRI_LITTLE);
            paths.add(Kernel.TRI_BIG);
            paths.add(Kernel.TRI_PRIME);
            Map<String, String> m = Kernel.readMany(paths.toArray(new String[0]));
            boolean bootExists = Shell.rootCached()
                    ? Shell.su("test -f " + Kernel.BOOT_SCRIPT + " && echo yes").out.contains("yes")
                    : new java.io.File(Kernel.BOOT_SCRIPT).exists();
            h.post(() -> {
                if (sysInfo != null) {
                    sysInfo.setText(getString(R.string.sys_info,
                            Kernel.release(),
                            Build.DEVICE + " · " + Build.MODEL,
                            Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")",
                            root ? "KernelSU-Next ✓" : getString(R.string.root_none)));
                }
                for (Map.Entry<String, TextView> e : thermalRows.entrySet()) {
                    e.getValue().setText(Kernel.fmtTemp(t.get(e.getKey())));
                }
                for (int i = 0; i < 3 && downRate[i] != null; i++) {
                    downRate[i].setProgress(Kernel.parseInt(
                            m.get(Kernel.CPU_POLICIES[i] + "/schedutil/down_rate_limit_us"),
                            30000));
                }
                refreshExtras(m);
                if (systemBoot != null) {
                    systemBoot.setText(bootExists
                            ? getString(R.string.boot_active, Kernel.BOOT_SCRIPT)
                            : getString(R.string.boot_inactive));
                    systemBoot.setTextColor(bootExists ? Ui.PRIMARY : Ui.DIM);
                }
            });
        });
    }

    // ------------------------------------------------------------------ helpers

    private Spinner spinner(String[] items, int selected) {
        Spinner sp = new Spinner(this, Spinner.MODE_DROPDOWN);
        sp.setAdapter(new DarkAdapter(this, items));
        sp.setSelection(Math.max(0, Math.min(items.length - 1, selected)), false);
        sp.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        return sp;
    }

    private void setSpinner(Spinner sp, String[] items, String selected) {
        if (sp == null || items == null) return;
        List<String> list = new ArrayList<>();
        for (String s : items) if (s != null && !s.trim().isEmpty()) list.add(s.trim());
        if (list.isEmpty()) list.add(selected);
        String[] arr = list.toArray(new String[0]);
        sp.setAdapter(new DarkAdapter(this, arr));
        int idx = list.indexOf(selected);
        sp.setSelection(idx >= 0 ? idx : 0, false);
    }

    private int nearest(int[] arr, int value) {
        int best = 0;
        int diff = Integer.MAX_VALUE;
        for (int i = 0; i < arr.length; i++) {
            int d = Math.abs(arr[i] - value);
            if (d < diff) { diff = d; best = i; }
        }
        return best;
    }

    private static String dots(String name) {
        return name.replace("-usr", "").replace("-", " ");
    }

    private final class SliderRow {
        final LinearLayout root;
        final SeekBar bar;
        final TextView value;
        final IntFunction<String> fmt;
        IntConsumer onChange;
        IntConsumer onCommit;

        SliderRow(String label, int max, int progress, IntFunction<String> fmt) {
            this.fmt = fmt;
            Context c = MainActivity.this;
            root = Ui.v(c);
            LinearLayout head = Ui.h(c);
            head.setPadding(0, Ui.dp(c, 8), 0, 0);
            TextView l = Ui.tv(c, label, 13, Ui.DIM, false);
            head.addView(l, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            value = Ui.tv(c, fmt.apply(progress), 13, Ui.PRIMARY, true);
            head.addView(value);
            root.addView(head);
            bar = Ui.seek(c, max, progress);
            root.addView(bar);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar sb, int p, boolean user) {
                    value.setText(SliderRow.this.fmt.apply(p));
                    if (user && !loading && SliderRow.this.onChange != null) {
                        SliderRow.this.onChange.accept(p);
                    }
                }
                @Override public void onStartTrackingTouch(SeekBar sb) { }
                @Override public void onStopTrackingTouch(SeekBar sb) {
                    if (!loading && SliderRow.this.onCommit != null) {
                        SliderRow.this.onCommit.accept(sb.getProgress());
                    }
                }
            });
        }

        void setProgress(int p) {
            loading = true;
            bar.setProgress(Math.max(0, Math.min(bar.getMax(), p)));
            value.setText(fmt.apply(bar.getProgress()));
            loading = false;
        }
    }

    private static final class DarkAdapter extends BaseAdapter {
        private final Context c;
        private final String[] items;

        DarkAdapter(Context c, String[] items) {
            this.c = c;
            this.items = items;
        }

        @Override public int getCount() { return items.length; }
        @Override public Object getItem(int i) { return items[i]; }
        @Override public long getItemId(int i) { return i; }

        private TextView make(int i, boolean dropdown) {
            TextView t = new TextView(c);
            t.setText(items[i]);
            t.setTextColor(Ui.TEXT);
            t.setTextSize(13.5f);
            t.setGravity(Gravity.CENTER_VERTICAL);
            if (dropdown) {
                t.setPadding(Ui.dp(c, 14), Ui.dp(c, 12), Ui.dp(c, 14), Ui.dp(c, 12));
                t.setBackgroundColor(Ui.SURFACE);
            } else {
                t.setPadding(Ui.dp(c, 10), 0, Ui.dp(c, 10), 0);
                t.setMinHeight(Ui.dp(c, 40));
            }
            return t;
        }

        @Override public View getView(int i, View convert, ViewGroup parent) {
            return make(i, false);
        }

        @Override public View getDropDownView(int i, View convert, ViewGroup parent) {
            return make(i, true);
        }
    }
}
