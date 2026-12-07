package id.sch.smanjenggawah.cbt;

import android.annotation.SuppressLint;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

public class MainActivity extends AppCompatActivity {

    private static final String CBT_URL = "https://smanjenggawah.github.io/cbt/";

    private WebView webView;
    private ProgressBar progressBar;
    private LinearLayout errorOverlay;
    private LinearLayout splitBlockOverlay;
    private LinearLayout focusBlockOverlay;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean isInternalDialogOpen = false;
    private boolean hasRequestedPin = false;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Blokir Screenshot, Rekam Layar, & Pratinjau Recent Apps
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
        );
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        // 2. Blokir & Sembunyikan Floating Apps / Overlay Pihak Ketiga (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getWindow().setHideOverlayWindows(true);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#1e3a8a"));

        // 3. WebView Utama
        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setAllowFileAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setUserAgentString(settings.getUserAgentString().replace("; wv", ""));

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.setOnLongClickListener(v -> true);
        webView.setLongClickable(false);

        // 4. Progress Bar Loading
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, 10
        );
        pbParams.gravity = Gravity.TOP;
        progressBar.setLayoutParams(pbParams);

        // 5. Overlay Error, Split-Screen, & Floating App / Fokus Hilang
        errorOverlay = createErrorOverlay();
        errorOverlay.setVisibility(View.GONE);

        splitBlockOverlay = createBlockOverlay(
                "MODE LAYAR BELAH DILARANG!",
                "Kembalikan aplikasi CBT SMAN Jenggawah ke mode layar penuh (tutup split-screen) untuk melanjutkan."
        );
        splitBlockOverlay.setVisibility(View.GONE);

        focusBlockOverlay = createBlockOverlay(
                "APLIKASI MENGAMBANG TERDETEKSI!",
                "Tutup jendela mengambang (floating app / pop-up / notifikasi) dan ketuk layar CBT untuk melanjutkan ujian."
        );
        focusBlockOverlay.setVisibility(View.GONE);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (isAllowedUrl(url)) {
                    return false;
                }
                Toast.makeText(MainActivity.this, "Akses halaman luar diblokir oleh CBT!", Toast.LENGTH_SHORT).show();
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) {
                    errorOverlay.setVisibility(View.VISIBLE);
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                }
            }
        });

        root.addView(webView);
        root.addView(progressBar);
        root.addView(errorOverlay);
        root.addView(splitBlockOverlay);
        root.addView(focusBlockOverlay);
        setContentView(root);

        enableImmersiveMode();
        checkMultiWindow();

        // 6. Konfirmasi Tombol Kembali (Back)
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                isInternalDialogOpen = true;
                AlertDialog dialog = new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Keluar Aplikasi CBT?")
                        .setMessage("Jika ujian sedang berlangsung, keluar dari aplikasi akan terhitung sebagai pelanggaran dan dapat mengunci lembar ujian.")
                        .setPositiveButton("Ya, Keluar", (d, w) -> {
                            keluarAman();
                        })
                        .setNegativeButton("Batal", null)
                        .create();
                dialog.setOnDismissListener(d -> {
                    isInternalDialogOpen = false;
                    enableImmersiveMode();
                });
                dialog.show();
            }
        });

        webView.loadUrl(CBT_URL);

        // 7. Aktifkan Screen Pinning (Sematkan Layar) setelah jendela siap
        mainHandler.postDelayed(this::cobaAktifkanScreenPinning, 900);
    }

    private void cobaAktifkanScreenPinning() {
        if (hasRequestedPin || isFinishing()) return;
        hasRequestedPin = true;
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null && am.getLockTaskModeState() == ActivityManager.LOCK_TASK_MODE_NONE) {
                isInternalDialogOpen = true;
                startLockTask();
                mainHandler.postDelayed(() -> isInternalDialogOpen = false, 2000);
            }
        } catch (Exception ignored) {
            isInternalDialogOpen = false;
        }
    }

    private void keluarAman() {
        try {
            stopLockTask();
        } catch (Exception ignored) {}
        finish();
    }

    private boolean isAllowedUrl(String url) {
        if (url == null || url.equals("about:blank")) return true;
        Uri uri = Uri.parse(url);
        String host = uri.getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        return host.equals("smanjenggawah.github.io")
                || host.equals("script.google.com")
                || host.equals("docs.google.com")
                || host.equals("accounts.google.com")
                || host.endsWith(".googleusercontent.com");
    }

    private LinearLayout createErrorOverlay() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#0f172a"));
        layout.setPadding(64, 64, 64, 64);

        TextView title = new TextView(this);
        title.setText("Koneksi Internet Terputus");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);

        TextView desc = new TextView(this);
        desc.setText("Pastikan data seluler atau WiFi sekolah aktif, lalu tekan tombol Muat Ulang.");
        desc.setTextColor(Color.parseColor("#cbd5e1"));
        desc.setTextSize(14);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, 20, 0, 40);

        Button btnRetry = new Button(this);
        btnRetry.setText("Muat Ulang CBT");
        btnRetry.setBackgroundColor(Color.parseColor("#2563eb"));
        btnRetry.setTextColor(Color.WHITE);
        btnRetry.setPadding(48, 24, 48, 24);
        btnRetry.setOnClickListener(v -> {
            errorOverlay.setVisibility(View.GONE);
            webView.loadUrl(CBT_URL);
        });

        layout.addView(title);
        layout.addView(desc);
        layout.addView(btnRetry);
        return layout;
    }

    private LinearLayout createBlockOverlay(String titleText, String descText) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#991b1b"));
        layout.setPadding(64, 64, 64, 64);
        layout.setClickable(true);
        layout.setFocusable(true);

        TextView title = new TextView(this);
        title.setText(titleText);
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);

        TextView desc = new TextView(this);
        desc.setText(descText);
        desc.setTextColor(Color.parseColor("#fee2e2"));
        desc.setTextSize(14);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, 24, 0, 0);

        layout.addView(title);
        layout.addView(desc);
        return layout;
    }

    private void enableImmersiveMode() {
        WindowInsetsControllerCompat controller =
                new WindowInsetsControllerCompat(getWindow(), getWindow().getDecorView());
        controller.setSystemBarsBehavior(
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        );
        controller.hide(WindowInsetsCompat.Type.systemBars());
    }

    private void checkMultiWindow() {
        boolean blocked = isInMultiWindowMode();
        splitBlockOverlay.setVisibility(blocked ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onMultiWindowModeChanged(boolean isInMultiWindowMode, Configuration newConfig) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig);
        checkMultiWindow();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            focusBlockOverlay.setVisibility(View.GONE);
            enableImmersiveMode();
            checkMultiWindow();
        } else if (!isInternalDialogOpen) {
            // Langsung tutup layar soal saat floating app / panel notifikasi mengambil fokus
            focusBlockOverlay.setVisibility(View.VISIBLE);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        focusBlockOverlay.setVisibility(View.GONE);
        enableImmersiveMode();
        checkMultiWindow();
    }
}
