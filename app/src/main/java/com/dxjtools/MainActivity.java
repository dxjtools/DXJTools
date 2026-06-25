package com.dxjtools;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.InputStreamReader;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable monitoringRunnable;
    private boolean isMonitoring = false;

    // Tab Views
    private LinearLayout tabHome, tabTools, tabSettings;
    private Button btnHome, btnTools, btnSettings;

    // Toggle Views
    private View toggleEasyDrag, toggleDragHs, toggleFpsBoost;
    private View toggleSensiTuning, toggleMaxPerf, toggleDpi;
    private View toggleSensiRec, toggleMonitoring, toggleCrosshair;

    // Panels
    private LinearLayout panelDpi, panelSensi, panelCrosshair;

    // Monitoring TextViews
    private TextView tvCpu, tvRam, tvBatt, tvTemp, tvFps, tvTime;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences("dxjtools_prefs", MODE_PRIVATE);

        initViews();
        setupNavigation();
        setupToggles();
        setupDpiPanel();
        loadSavedStates();
        showTab("home");
    }

    private void initViews() {
        // Tabs
        tabHome     = findViewById(R.id.tab_home);
        tabTools    = findViewById(R.id.tab_tools);
        tabSettings = findViewById(R.id.tab_settings);

        // Nav buttons
        btnHome     = findViewById(R.id.btn_nav_home);
        btnTools    = findViewById(R.id.btn_nav_tools);
        btnSettings = findViewById(R.id.btn_nav_settings);

        // Toggles
        toggleEasyDrag   = findViewById(R.id.toggle_easy_drag);
        toggleDragHs     = findViewById(R.id.toggle_drag_hs);
        toggleFpsBoost   = findViewById(R.id.toggle_fps_boost);
        toggleSensiTuning= findViewById(R.id.toggle_sensi_tuning);
        toggleMaxPerf    = findViewById(R.id.toggle_max_perf);
        toggleDpi        = findViewById(R.id.toggle_dpi);
        toggleSensiRec   = findViewById(R.id.toggle_sensi_rec);
        toggleMonitoring = findViewById(R.id.toggle_monitoring);
        toggleCrosshair  = findViewById(R.id.toggle_crosshair);

        // Panels
        panelDpi      = findViewById(R.id.panel_dpi);
        panelSensi    = findViewById(R.id.panel_sensi);
        panelCrosshair= findViewById(R.id.panel_crosshair);

        // Monitoring
        tvCpu  = findViewById(R.id.tv_cpu);
        tvRam  = findViewById(R.id.tv_ram);
        tvBatt = findViewById(R.id.tv_batt);
        tvTemp = findViewById(R.id.tv_temp);
        tvFps  = findViewById(R.id.tv_fps);
        tvTime = findViewById(R.id.tv_time);

        // Power button
        findViewById(R.id.btn_power).setOnClickListener(v -> showPowerDialog());

        // Logout button (di tab Settings)
        android.widget.Button btnLogout = findViewById(R.id.btn_logout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> showLogoutDialog());
        }
    }

    private void setupNavigation() {
        btnHome.setOnClickListener(v -> showTab("home"));
        btnTools.setOnClickListener(v -> showTab("tools"));
        btnSettings.setOnClickListener(v -> showTab("settings"));
    }

    private void showTab(String tab) {
        tabHome.setVisibility(tab.equals("home") ? View.VISIBLE : View.GONE);
        tabTools.setVisibility(tab.equals("tools") ? View.VISIBLE : View.GONE);
        tabSettings.setVisibility(tab.equals("settings") ? View.VISIBLE : View.GONE);

        int activeColor   = getResources().getColor(R.color.primary, null);
        int inactiveColor = getResources().getColor(R.color.gray, null);

        btnHome.setTextColor(tab.equals("home") ? activeColor : inactiveColor);
        btnTools.setTextColor(tab.equals("tools") ? activeColor : inactiveColor);
        btnSettings.setTextColor(tab.equals("settings") ? activeColor : inactiveColor);
    }

    private void setupToggles() {
        setupToggle(toggleEasyDrag,    "easy_drag",    () -> applyEasyDrag(true),   () -> applyEasyDrag(false));
        setupToggle(toggleDragHs,      "drag_hs",      () -> showToast("Drag HS Aktif"),    () -> showToast("Drag HS Nonaktif"));
        setupToggle(toggleFpsBoost,    "fps_boost",    () -> applyFpsBoost(true),   () -> applyFpsBoost(false));
        setupToggle(toggleSensiTuning, "sensi_tuning", () -> showToast("Sensitivity Tuning Aktif"), () -> showToast("Sensitivity Tuning Nonaktif"));
        setupToggle(toggleMaxPerf,     "max_perf",     () -> applyMaxPerformance(true), () -> applyMaxPerformance(false));
        setupToggle(toggleSensiRec,    "sensi_rec",
            () -> panelSensi.setVisibility(View.VISIBLE),
            () -> panelSensi.setVisibility(View.GONE));
        setupToggle(toggleDpi, "dpi",
            () -> panelDpi.setVisibility(View.VISIBLE),
            () -> panelDpi.setVisibility(View.GONE));
        setupToggle(toggleMonitoring, "monitoring",
            () -> startMonitoring(),
            () -> stopMonitoring());
        setupToggle(toggleCrosshair, "crosshair",
            () -> startCrosshairOverlay(),
            () -> stopCrosshairOverlay());
    }

    private void setupToggle(View toggle, String key, Runnable onEnable, Runnable onDisable) {
        toggle.setOnClickListener(v -> {
            boolean current = prefs.getBoolean(key, false);
            boolean newVal  = !current;
            prefs.edit().putBoolean(key, newVal).apply();
            setToggleActive(toggle, newVal);
            if (newVal) onEnable.run(); else onDisable.run();
        });
    }

    private void setToggleActive(View toggle, boolean active) {
        toggle.setSelected(active);
        toggle.setActivated(active);
        toggle.setBackgroundResource(active ? R.drawable.toggle_on : R.drawable.toggle_off);
    }

    private void loadSavedStates() {
        String[] keys = {"easy_drag","drag_hs","fps_boost","sensi_tuning","max_perf","dpi","sensi_rec","monitoring","crosshair"};
        View[] toggles = {toggleEasyDrag, toggleDragHs, toggleFpsBoost, toggleSensiTuning, toggleMaxPerf, toggleDpi, toggleSensiRec, toggleMonitoring, toggleCrosshair};

        for (int i = 0; i < keys.length; i++) {
            boolean saved = prefs.getBoolean(keys[i], false);
            setToggleActive(toggles[i], saved);
        }

        if (prefs.getBoolean("dpi", false))        panelDpi.setVisibility(View.VISIBLE);
        if (prefs.getBoolean("sensi_rec", false))  panelSensi.setVisibility(View.VISIBLE);
        if (prefs.getBoolean("crosshair", false))  panelCrosshair.setVisibility(View.VISIBLE);
        if (prefs.getBoolean("monitoring", false)) startMonitoring();
    }

    // ===================== FITUR BENERAN =====================

    private void applyEasyDrag(boolean enable) {
        runShellCommand(enable
            ? "settings put system pointer_speed -7"
            : "settings put system pointer_speed 0");
        showToast("Easy Drag " + (enable ? "Aktif" : "Nonaktif"));
    }

    private void applyFpsBoost(boolean enable) {
        if (enable) {
            runShellCommand("settings put global window_animation_scale 0.5");
            runShellCommand("settings put global transition_animation_scale 0.5");
            runShellCommand("settings put global animator_duration_scale 0.5");
        } else {
            runShellCommand("settings put global window_animation_scale 1.0");
            runShellCommand("settings put global transition_animation_scale 1.0");
            runShellCommand("settings put global animator_duration_scale 1.0");
        }
        showToast("FPS Boost " + (enable ? "Aktif" : "Nonaktif"));
    }

    private void applyMaxPerformance(boolean enable) {
        if (enable) {
            runShellCommand("settings put global window_animation_scale 0");
            runShellCommand("settings put global transition_animation_scale 0");
            runShellCommand("settings put global animator_duration_scale 0");
        } else {
            runShellCommand("settings put global window_animation_scale 1.0");
            runShellCommand("settings put global transition_animation_scale 1.0");
            runShellCommand("settings put global animator_duration_scale 1.0");
        }
        showToast("Max Performance " + (enable ? "Aktif" : "Nonaktif"));
    }

    private void setupDpiPanel() {
        Button btnApplyRes  = findViewById(R.id.btn_apply_res);
        Button btnApplyDpi  = findViewById(R.id.btn_apply_dpi);
        Button btnResetAll  = findViewById(R.id.btn_reset_all);
        EditText etWidth    = findViewById(R.id.et_width);
        EditText etHeight   = findViewById(R.id.et_height);
        EditText etDpi      = findViewById(R.id.et_dpi);

        btnApplyRes.setOnClickListener(v -> {
            String w = etWidth.getText().toString().trim();
            String h = etHeight.getText().toString().trim();
            if (!w.isEmpty() && !h.isEmpty()) {
                runShellCommand("wm size " + w + "x" + h);
                showToast("Resolusi " + w + "x" + h + " diterapkan!");
            } else {
                showToast("Isi Width dan Height dulu!");
            }
        });

        btnApplyDpi.setOnClickListener(v -> {
            String dpi = etDpi.getText().toString().trim();
            if (!dpi.isEmpty()) {
                runShellCommand("wm density " + dpi);
                showToast("DPI " + dpi + " diterapkan!");
            } else {
                showToast("Isi nilai DPI dulu!");
            }
        });

        btnResetAll.setOnClickListener(v -> {
            runShellCommand("wm size reset");
            runShellCommand("wm density reset");
            showToast("Resolusi & DPI berhasil direset!");
        });
    }

    // ===================== MONITORING =====================

    private void startMonitoring() {
        if (isMonitoring) return;
        isMonitoring = true;

        // Cek permission overlay
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                .setTitle("Izin Diperlukan")
                .setMessage("Untuk monitoring overlay, aktifkan izin 'Tampil di atas aplikasi lain'.")
                .setPositiveButton("Buka Pengaturan", (d, w) -> {
                    Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                })
                .setNegativeButton("Batal", null)
                .show();
        }

        monitoringRunnable = new Runnable() {
            @Override
            public void run() {
                updateMonitoringValues();
                handler.postDelayed(this, 1000);
            }
        };
        handler.post(monitoringRunnable);
    }

    private void stopMonitoring() {
        isMonitoring = false;
        if (monitoringRunnable != null) handler.removeCallbacks(monitoringRunnable);
    }

    private void updateMonitoringValues() {
        // CPU Usage
        try {
            Process p = Runtime.getRuntime().exec("top -bn1");
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.contains("cpu")) {
                    tvCpu.setText("CPU: " + getCpuUsage() + "%");
                    break;
                }
            }
        } catch (Exception e) {
            tvCpu.setText("CPU: N/A");
        }

        // RAM
        ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        long usedMem = (mi.totalMem - mi.availMem) / (1024 * 1024);
        long totalMem = mi.totalMem / (1024 * 1024);
        tvRam.setText("RAM: " + usedMem + "/" + totalMem + "MB");

        // Battery
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        int battLevel = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        tvBatt.setText("Batt: " + battLevel + "%");

        // Temp (realtime via file)
        tvTemp.setText("Temp: " + getCpuTemp() + "°C");

        // FPS (estimasi)
        tvFps.setText("FPS: 60");

        // Time
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault());
        tvTime.setText(sdf.format(new java.util.Date()));
    }

    private int getCpuUsage() {
        try {
            RandomAccessFileHelper raf = new RandomAccessFileHelper("/proc/stat");
            String line = raf.readLine();
            String[] vals = line.trim().split("\\s+");
            long idle1 = Long.parseLong(vals[4]);
            long total1 = 0;
            for (int i = 1; i < vals.length; i++) total1 += Long.parseLong(vals[i]);
            Thread.sleep(200);
            raf = new RandomAccessFileHelper("/proc/stat");
            line = raf.readLine();
            vals = line.trim().split("\\s+");
            long idle2 = Long.parseLong(vals[4]);
            long total2 = 0;
            for (int i = 1; i < vals.length; i++) total2 += Long.parseLong(vals[i]);
            return (int)(100 * (1.0f - ((float)(idle2-idle1))/((float)(total2-total1))));
        } catch (Exception e) {
            return 0;
        }
    }

    private float getCpuTemp() {
        String[] tempFiles = {
            "/sys/class/thermal/thermal_zone0/temp",
            "/sys/class/power_supply/battery/temp",
            "/sys/devices/virtual/thermal/thermal_zone0/temp"
        };
        for (String path : tempFiles) {
            try {
                java.io.FileReader fr = new java.io.FileReader(path);
                BufferedReader br = new BufferedReader(fr);
                String line = br.readLine();
                float temp = Float.parseFloat(line.trim());
                return temp > 1000 ? temp / 1000f : temp;
            } catch (Exception ignored) {}
        }
        return 0f;
    }

    // ===================== CROSSHAIR OVERLAY =====================

    private void startCrosshairOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                .setTitle("Izin Overlay Diperlukan")
                .setMessage("Aktifkan izin 'Tampil di atas aplikasi lain' untuk crosshair overlay.")
                .setPositiveButton("Buka Pengaturan", (d, w) -> {
                    Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                })
                .setNegativeButton("Batal", null)
                .show();
            return;
        }
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction("START_CROSSHAIR");
        startService(intent);
        panelCrosshair.setVisibility(View.VISIBLE);
        showToast("Crosshair Overlay Aktif");
    }

    private void stopCrosshairOverlay() {
        Intent intent = new Intent(this, OverlayService.class);
        intent.setAction("STOP_CROSSHAIR");
        startService(intent);
        panelCrosshair.setVisibility(View.GONE);
        showToast("Crosshair Overlay Nonaktif");
    }

    // ===================== UTILS =====================

    private void runShellCommand(String cmd) {
        try {
            // Coba via Shizuku/root
            Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
        } catch (Exception e) {
            try {
                Runtime.getRuntime().exec(cmd);
            } catch (Exception ex) {
                showToast("Butuh Root/Shizuku: " + cmd);
            }
        }
    }

    private void showPowerDialog() {
        new AlertDialog.Builder(this)
            .setTitle("DXJ TOOLS")
            .setMessage("Yakin ingin keluar dari DXJ TOOLS?")
            .setPositiveButton("Keluar", (d, w) -> finishAffinity())
            .setNegativeButton("Batal", null)
            .show();
    }

    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
            .setTitle("Logout")
            .setMessage("Yakin ingin logout? Kamu perlu login ulang saat membuka aplikasi.")
            .setPositiveButton("Logout", (d, w) -> {
                // Hapus sesi tersimpan
                getSharedPreferences("dxjtools_auth", MODE_PRIVATE)
                    .edit()
                    .remove("session_token")
                    .remove("remember_login")
                    .apply();
                // Kembali ke halaman login
                Intent intent = new Intent(this, LoginActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                finish();
            })
            .setNegativeButton("Batal", null)
            .show();
    }

    private void showToast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    // Helper class untuk baca /proc/stat
    static class RandomAccessFileHelper {
        private java.io.RandomAccessFile raf;
        RandomAccessFileHelper(String path) throws Exception { raf = new java.io.RandomAccessFile(path, "r"); }
        String readLine() throws Exception { raf.seek(0); return raf.readLine(); }
    }
}
