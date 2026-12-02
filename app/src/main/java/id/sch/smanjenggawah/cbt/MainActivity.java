package id.sch.smanjenggawah.cbt;

import android.annotation.SuppressLint;
import android.app.AlertDialog;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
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

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 1. Blokir Screenshot, Rekam Layar, dan Pratinjau Recent Apps
        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
        );
        // Jaga layar tetap menyala saat ujian
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#1e3a8a"));

        // 2. WebView Utama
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

        // Aktifkan Cookie pihak ketiga (wajib untuk Google Apps Script & Embed Google Form)
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        // Nonaktifkan klik tahan (copy-paste) pada level WebView
        webView.setOnLongClickListener(v -> true);
        webView.setLongClickable(false);

        // 3. Progress Bar Loading Tipis di Atas
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, 10
        );
        pbParams.gravity = Gravity.TOP;
        progressBar.setLayoutParams(pbParams);

        // 4. Overlay Error Koneksi
        errorOverlay = createErrorOverlay();
        errorOverlay.setVisibility(View.GONE);

        // 5. Overlay Pemblokir Split-Screen / Jendela Mengambang
        splitBlockOverlay = createSplitBlockOverlay();
        splitBlockOverlay.setVisibility(View.GONE);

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
        setContentView(root);

        enableImmersiveMode();
        checkMultiWindow();

        // 6. Cegah keluar tidak sengaja lewat tombol Back
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Keluar Aplikasi CBT?")
                        .setMessage("Jika ujian sedang berlangsung, keluar dari aplikasi akan terhitung sebagai pelanggaran dan dapat mengunci lembar ujian.")
                        .setPositiveButton("Ya, Keluar", (d, w) -> finish())
                        .setNegativeButton("Batal", null)
                        .show();
            }
        });

        webView.loadUrl(CBT_URL);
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

    private LinearLayout createSplitBlockOverlay() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#991b1b"));
        layout.setPadding(64, 64, 64, 64);

        TextView title = new TextView(this);
        title.setText("MODE LAYAR BELAH DILARANG!");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);

        TextView desc = new TextView(this);
        desc.setText("Kembalikan aplikasi CBT SMAN Jenggawah ke mode layar penuh (tutup split-screen / jendela mengambang) untuk melanjutkan.");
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
            enableImmersiveMode();
            checkMultiWindow();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        enableImmersiveMode();
        checkMultiWindow();
    }
}
