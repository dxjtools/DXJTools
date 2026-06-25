package com.dxjtools;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {

    // ─────────────────────────────────────────────────────────
    //  KEYAUTH CONFIG — ganti dengan data aplikasi kamu di
    //  https://keyauth.cc/app/ → Settings → App Credentials
    // ─────────────────────────────────────────────────────────
    private static final String KEYAUTH_NAME    = "Rehandedireno's Application";       // Application Name
    private static final String KEYAUTH_OWNERID = "kNGZBgRpwy";  // Owner ID
    private static final String KEYAUTH_SECRET  = "0fb06137d88a9aa6a4f0146b2126e75ac9d83429c6ff6ce0c1f3bc986b8515aa";// Application Secret
    private static final String KEYAUTH_VERSION = "1.0";          // Application Version
    private static final String KEYAUTH_API_URL = "https://keyauth.win/api/1.2/";
    // ─────────────────────────────────────────────────────────

    private static final String PREFS_NAME        = "dxjtools_auth";
    private static final String KEY_SESSION        = "session_token";
    private static final String KEY_USERNAME       = "saved_username";
    private static final String KEY_REMEMBER       = "remember_login";

    private EditText etUsername, etPassword;
    private Button   btnLogin;
    private ProgressBar progressBar;
    private TextView tvStatus;
    private LinearLayout layoutForm;

    private SharedPreferences prefs;
    private ExecutorService executor = Executors.newSingleThreadExecutor();
    private Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Immersive / fullscreen agar terlihat premium
        getWindow().setFlags(
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        );

        setContentView(R.layout.activity_login);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        initViews();

        // Jika sudah pernah login & remember aktif, skip ke MainActivity
        if (prefs.getBoolean(KEY_REMEMBER, false)) {
            String savedSession = prefs.getString(KEY_SESSION, null);
            if (savedSession != null && !savedSession.isEmpty()) {
                navigateToMain();
                return;
            }
        }

        // Pre-fill username jika pernah disimpan
        String savedUser = prefs.getString(KEY_USERNAME, "");
        if (!savedUser.isEmpty()) etUsername.setText(savedUser);

        btnLogin.setOnClickListener(v -> attemptLogin());
    }

    private void initViews() {
        etUsername  = findViewById(R.id.et_username);
        etPassword  = findViewById(R.id.et_password);
        btnLogin    = findViewById(R.id.btn_login);
        progressBar = findViewById(R.id.progress_login);
        tvStatus    = findViewById(R.id.tv_status);
        layoutForm  = findViewById(R.id.layout_form);
    }

    private void attemptLogin() {
        String username = etUsername.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (username.isEmpty()) {
            showError("Username tidak boleh kosong");
            return;
        }
        if (password.isEmpty()) {
            showError("Password tidak boleh kosong");
            return;
        }

        setLoading(true);
        setStatus("Menghubungkan ke server...");

        executor.execute(() -> {
            try {
                // ── Step 1: Init KeyAuth ──────────────────────────────
                String sessionId = keyauthInit();
                if (sessionId == null) {
                    showErrorOnMain("Gagal inisialisasi server. Coba lagi.");
                    return;
                }

                // ── Step 2: Login ────────────────────────────────────
                mainHandler.post(() -> setStatus("Memverifikasi akun..."));

                boolean loginOk = keyauthLogin(sessionId, username, password);
                if (!loginOk) return; // error sudah di-handle di dalam method

                // ── Step 3: Simpan sesi & lanjut ────────────────────
                prefs.edit()
                    .putString(KEY_SESSION, sessionId)
                    .putString(KEY_USERNAME, username)
                    .putBoolean(KEY_REMEMBER, true)
                    .apply();

                mainHandler.post(() -> {
                    setStatus("Login berhasil! Memuat aplikasi...");
                    new Handler(Looper.getMainLooper()).postDelayed(this::navigateToMain, 800);
                });

            } catch (Exception e) {
                showErrorOnMain("Error: " + e.getMessage());
            }
        });
    }

    /** KeyAuth /init — returns sessionid or null on failure */
    private String keyauthInit() throws Exception {
        String params = "type=init"
            + "&ver="     + URLEncoder.encode(KEYAUTH_VERSION, "UTF-8")
            + "&name="    + URLEncoder.encode(KEYAUTH_NAME,    "UTF-8")
            + "&ownerid=" + URLEncoder.encode(KEYAUTH_OWNERID, "UTF-8");

        JSONObject resp = postToKeyAuth(params);
        if (resp == null) return null;
        if (!resp.optBoolean("success", false)) return null;
        return resp.optString("sessionid", null);
    }

    /** KeyAuth /login */
    private boolean keyauthLogin(String sessionId, String user, String pass) throws Exception {
        String hwid = android.provider.Settings.Secure.getString(
            getContentResolver(),
            android.provider.Settings.Secure.ANDROID_ID
        );

        String params = "type=login"
            + "&username=" + URLEncoder.encode(user,      "UTF-8")
            + "&pass="     + URLEncoder.encode(pass,      "UTF-8")
            + "&hwid="     + URLEncoder.encode(hwid,      "UTF-8")
            + "&sessionid="+ URLEncoder.encode(sessionId, "UTF-8")
            + "&name="     + URLEncoder.encode(KEYAUTH_NAME, "UTF-8")
            + "&ownerid="  + URLEncoder.encode(KEYAUTH_OWNERID, "UTF-8");

        JSONObject resp = postToKeyAuth(params);
        if (resp == null) {
            showErrorOnMain("Tidak dapat terhubung ke server.");
            return false;
        }
        if (!resp.optBoolean("success", false)) {
            String msg = resp.optString("message", "Login gagal.");
            showErrorOnMain(msg);
            return false;
        }
        return true;
    }

    private JSONObject postToKeyAuth(String params) {
        try {
            URL url = new URL(KEYAUTH_API_URL);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            conn.setRequestProperty("User-Agent",   "KeyAuth");

            OutputStream os = conn.getOutputStream();
            os.write(params.getBytes("UTF-8"));
            os.flush();

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            return new JSONObject(sb.toString());
        } catch (Exception e) {
            return null;
        }
    }

    // ── UI Helpers ────────────────────────────────────────────

    private void setLoading(boolean loading) {
        runOnUiThread(() -> {
            progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
            btnLogin.setEnabled(!loading);
            btnLogin.setText(loading ? "Memuat..." : "MASUK");
            etUsername.setEnabled(!loading);
            etPassword.setEnabled(!loading);
        });
    }

    private void setStatus(String msg) {
        runOnUiThread(() -> {
            tvStatus.setText(msg);
            tvStatus.setVisibility(View.VISIBLE);
            tvStatus.setTextColor(getResources().getColor(R.color.gray, null));
        });
    }

    private void showError(String msg) {
        tvStatus.setText(msg);
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.setTextColor(getResources().getColor(R.color.primary, null));
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    private void showErrorOnMain(String msg) {
        mainHandler.post(() -> {
            setLoading(false);
            showError(msg);
        });
    }

    private void navigateToMain() {
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }
}
