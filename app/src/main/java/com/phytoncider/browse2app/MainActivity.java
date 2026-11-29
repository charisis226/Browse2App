package com.phytoncider.browse2app;

import android.Manifest;
import android.app.DownloadManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.List;

public class MainActivity extends AppCompatActivity {

    /** 백그라운드에 이 시간 이상 있다가 돌아오면 다시 잠근다. */
    private static final long RELOCK_AFTER_MS = 30_000;

    private View menuButton;
    private View hamburgerButton;
    private androidx.drawerlayout.widget.DrawerLayout drawer;
    private android.widget.LinearLayout drawerProfiles;
    private View lockView;
    private boolean locked = true;
    private boolean authInProgress;
    private long stoppedAt;

    private Config config;
    private WebView webView;
    private SwipeRefreshLayout swipe;
    private ProgressBar progress;
    private View errorView;
    private TextView errorDetail;

    private String loadedUrl;
    private boolean sslFailed;

    private ValueCallback<Uri[]> filePathCallback;
    private ActivityResultLauncher<Intent> fileChooser;
    private ActivityResultLauncher<String> storagePermission;
    private Runnable pendingDownload;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        EdgeInsets.apply(this);
        setSupportActionBar(findViewById(R.id.toolbar));
        config = new Config(this);

        webView = findViewById(R.id.webview);
        swipe = findViewById(R.id.swipe);
        progress = findViewById(R.id.progress);
        errorView = findViewById(R.id.error_view);
        errorDetail = findViewById(R.id.error_detail);
        menuButton = findViewById(R.id.menu_button);
        lockView = findViewById(R.id.lock_view);
        hamburgerButton = findViewById(R.id.hamburger_button);
        drawer = findViewById(R.id.drawer);
        drawerProfiles = findViewById(R.id.drawer_profiles);
        applyThemeColors();

        // 웹 화면 제스처와 겹치지 않도록 스와이프로는 열지 않고, 햄버거 버튼으로만 연다.
        drawer.setDrawerLockMode(androidx.drawerlayout.widget.DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        hamburgerButton.setOnClickListener(v -> openProfileDrawer());
        findViewById(R.id.drawer_reorder).setOnClickListener(v -> {
            drawer.closeDrawers();
            startActivity(new Intent(this, ReorderActivity.class));
        });
        findViewById(R.id.drawer_settings).setOnClickListener(v -> {
            drawer.closeDrawers();
            openSettings();
        });
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setHomeAsUpIndicator(R.drawable.ic_hamburger);
        }

        menuButton.setOnClickListener(v -> {
            androidx.appcompat.widget.PopupMenu pm = new androidx.appcompat.widget.PopupMenu(this, v);
            pm.getMenuInflater().inflate(R.menu.main, pm.getMenu());
            showMenuIcons(pm.getMenu());
            pm.setOnMenuItemClickListener(this::onOptionsItemSelected);
            pm.show();
        });
        findViewById(R.id.btn_unlock).setOnClickListener(v -> authenticate());

        fileChooser = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (filePathCallback == null) return;
            Uri[] uris = WebChromeClient.FileChooserParams.parseResult(result.getResultCode(), result.getData());
            filePathCallback.onReceiveValue(uris);
            filePathCallback = null;
        });

        storagePermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            Runnable r = pendingDownload;
            pendingDownload = null;
            if (granted && r != null) r.run();
            else Toast.makeText(this, "저장 권한이 필요합니다.", Toast.LENGTH_SHORT).show();
        });

        setupWebView();

        swipe.setOnRefreshListener(this::reload);
        swipe.setOnChildScrollUpCallback((parent, child) -> webView.getScrollY() > 0);

        findViewById(R.id.btn_retry).setOnClickListener(v -> loadUrl(config.url()));
        findViewById(R.id.btn_open_settings).setOnClickListener(v -> openSettings());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (drawer.isDrawerOpen(androidx.core.view.GravityCompat.START)) {
                    drawer.closeDrawers();
                } else if (!locked && errorView.getVisibility() != View.VISIBLE && webView.canGoBack()) {
                    webView.goBack();
                } else {
                    finish();
                }
            }
        });
    }

    private void setupWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setAllowFileAccess(false);

        // 비밀번호 관리자(Google, 삼성 패스, Bitwarden 등)의 자동 완성·저장 제안을 허용한다.
        if (Build.VERSION.SDK_INT >= 26) {
            webView.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        }

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                String sch = u.getScheme();
                if (sch == null || "http".equals(sch) || "https".equals(sch)
                        || "about".equals(sch) || "blob".equals(sch)
                        || "data".equals(sch) || "javascript".equals(sch)) {
                    return false;
                }
                // 안전한 스킴만 외부 앱으로 연다 (intent:, content: 등은 차단)
                if (!"mailto".equals(sch) && !"tel".equals(sch)
                        && !"sms".equals(sch) && !"geo".equals(sch)) {
                    return true;
                }
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, u);
                    i.addCategory(Intent.CATEGORY_BROWSABLE);
                    i.setComponent(null);
                    i.setSelector(null);
                    startActivity(i);
                } catch (Exception ignored) {
                    // 처리할 앱이 없으면 무시
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                sslFailed = false;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                swipe.setRefreshing(false);
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame() || sslFailed) return;
                showError(error.getDescription() + "\n" + request.getUrl());
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                String errHost = Uri.parse(error.getUrl()).getHost();
                Config.Profile ap = config.activeProfile();
                boolean sameHost = ap != null && errHost != null
                        && errHost.equalsIgnoreCase(ap.host.trim());
                String fp = CertUtil.sha256(error.getCertificate());

                // 사용자가 직접 지문을 확인해 등록한 바로 그 인증서일 때만 통과시킨다.
                if (sameHost && CertUtil.same(fp, config.trustedCert())) {
                    handler.proceed();
                    return;
                }

                sslFailed = true;
                handler.cancel();
                if (sameHost && fp != null && error.getUrl().startsWith("https")
                        && view.getUrl() != null) {
                    askTrustCertificate(error, fp);
                } else {
                    showError(getString(R.string.error_ssl));
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress < 100 ? View.VISIBLE : View.GONE);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                try {
                    fileChooser.launch(params.createIntent());
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, length) ->
                startDownload(url, userAgent, contentDisposition, mimeType));
    }

    private void startDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        Runnable job = () -> {
            try {
                String name = URLUtil.guessFileName(url, contentDisposition, mimeType);
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                if (mimeType != null) req.setMimeType(mimeType);
                String cookie = CookieManager.getInstance().getCookie(url);
                if (cookie != null) req.addRequestHeader("Cookie", cookie);
                if (userAgent != null) req.addRequestHeader("User-Agent", userAgent);
                req.setTitle(name);
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(req);
                Toast.makeText(this, "다운로드 시작: " + name, Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(this, "다운로드 실패: " + e.getMessage(), Toast.LENGTH_LONG).show();
            }
        };

        // Android 9 이하는 공용 다운로드 폴더에 쓰려면 저장 권한이 필요하다.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingDownload = job;
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        } else {
            job.run();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!config.isConfigured()) {
            openSettings();
            return;
        }
        if (config.keepScreenOn()) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        applyFullscreen(config.fullscreen());
        webView.onResume();
        String url = config.url();
        if (!url.equals(loadedUrl)) loadUrl(url);
        updateLock();
    }

    @Override
    protected void onStop() {
        stoppedAt = SystemClock.elapsedRealtime();
        super.onStop();
    }

    private void applyFullscreen(boolean fs) {
        if (getSupportActionBar() != null) {
            if (fs) getSupportActionBar().hide();
            else getSupportActionBar().show();
        }
        WindowInsetsControllerCompat c =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (fs) {
            c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsetsCompat.Type.systemBars());
        } else {
            c.show(WindowInsetsCompat.Type.systemBars());
        }
        menuButton.setVisibility(fs ? View.VISIBLE : View.GONE);
        hamburgerButton.setVisibility(fs ? View.VISIBLE : View.GONE);
        // 전체화면에서는 카메라 구멍 영역까지 화면을 쓰고, 일반 모드에서는 그 아래부터 그린다.
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = fs
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            getWindow().setAttributes(lp);
        }
        androidx.core.view.ViewCompat.requestApplyInsets(getWindow().getDecorView());
    }

    // ---- 앱 잠금 ----

    private void updateLock() {
        if (!config.biometric()) {
            locked = false;
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            lockView.setVisibility(View.GONE);
            return;
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); // 최근 앱 화면 가림
        if (!locked && stoppedAt > 0
                && SystemClock.elapsedRealtime() - stoppedAt > RELOCK_AFTER_MS) {
            locked = true;
        }
        if (locked) {
            lockView.setVisibility(View.VISIBLE);
            if (!authInProgress) authenticate();
        } else {
            lockView.setVisibility(View.GONE);
        }
    }

    private void authenticate() {
        if (authInProgress) return;
        if (BiometricManager.from(this).canAuthenticate(SettingsActivity.AUTHENTICATORS)
                != BiometricManager.BIOMETRIC_SUCCESS) {
            // 기기에 잠금 수단이 없으면 잠글 수 없으므로 통과시킨다.
            locked = false;
            lockView.setVisibility(View.GONE);
            return;
        }
        authInProgress = true;
        BiometricPrompt prompt = new BiometricPrompt(this, ContextCompat.getMainExecutor(this),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                        authInProgress = false;
                        locked = false;
                        lockView.setVisibility(View.GONE);
                    }

                    @Override
                    public void onAuthenticationError(int code, CharSequence msg) {
                        authInProgress = false; // 잠금 화면의 버튼으로 다시 시도
                    }
                });
        prompt.authenticate(new BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.unlock_prompt_title))
                .setAllowedAuthenticators(SettingsActivity.AUTHENTICATORS)
                .build());
    }

    @Override
    protected void onPause() {
        webView.onPause();
        CookieManager.getInstance().flush();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        webView.destroy();
        super.onDestroy();
    }

    private void loadUrl(String url) {
        loadedUrl = url;
        hideError();
        webView.loadUrl(url);
    }

    private void reload() {
        if (errorView.getVisibility() == View.VISIBLE) loadUrl(config.url());
        else webView.reload();
    }

    private boolean trustDialogShowing;

    /** 인증서 오류가 났을 때 지문을 보여주고, 사용자가 확인하면 그 인증서만 신뢰 목록에 등록한다. */
    private void askTrustCertificate(SslError error, String fingerprint) {
        showError(getString(R.string.error_ssl));
        if (trustDialogShowing) return;
        trustDialogShowing = true;

        android.net.http.SslCertificate c = error.getCertificate();
        String reason;
        switch (error.getPrimaryError()) {
            case SslError.SSL_EXPIRED: reason = getString(R.string.ssl_reason_expired); break;
            case SslError.SSL_NOTYETVALID: reason = getString(R.string.ssl_reason_notyet); break;
            case SslError.SSL_IDMISMATCH: reason = getString(R.string.ssl_reason_mismatch); break;
            default: reason = getString(R.string.ssl_reason_untrusted); break;
        }
        String msg = getString(R.string.trust_msg,
                reason,
                c.getIssuedTo() == null ? "-" : c.getIssuedTo().getCName(),
                c.getIssuedBy() == null ? "-" : c.getIssuedBy().getCName(),
                fingerprint);

        new AlertDialog.Builder(this)
                .setTitle(R.string.trust_title)
                .setMessage(msg)
                .setPositiveButton(R.string.trust_yes, (d, w) -> {
                    config.setTrustedCert(fingerprint);
                    loadUrl(config.url());
                })
                .setNegativeButton(R.string.import_cancel, null)
                .setOnDismissListener(d -> trustDialogShowing = false)
                .show();
    }

    private void showError(String detail) {
        swipe.setRefreshing(false);
        errorDetail.setText(detail);
        errorView.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorView.setVisibility(View.GONE);
    }

    /**
     * 라이트/다크 전환 시 이 화면은 다시 만들어지지 않으므로(configChanges=uiMode),
     * 이미 그려 둔 뷰의 색을 현재 테마 값으로 직접 다시 칠한다.
     */
    private void applyThemeColors() {
        int bg = ContextCompat.getColor(this, R.color.ui_bg);
        int text = ContextCompat.getColor(this, R.color.ui_text);
        findViewById(R.id.drawer_panel).setBackgroundColor(bg);
        findViewById(R.id.error_view).setBackgroundColor(bg);
        findViewById(R.id.lock_view).setBackgroundColor(bg);
        ((TextView) findViewById(R.id.drawer_title)).setTextColor(text);
        ((TextView) findViewById(R.id.drawer_reorder)).setTextColor(text);
        ((TextView) findViewById(R.id.drawer_settings)).setTextColor(text);
        ((TextView) findViewById(R.id.error_title)).setTextColor(text);
        errorDetail.setTextColor(text);
        ((TextView) findViewById(R.id.lock_title)).setTextColor(text);
    }

    @Override
    public void onConfigurationChanged(@androidx.annotation.NonNull android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyThemeColors();
        androidx.core.view.ViewCompat.requestApplyInsets(getWindow().getDecorView());
    }

    /** 왼쪽 서랍을 열고 프로필 목록을 채운다. 항목을 누르면 바로 전환된다. */
    private void openProfileDrawer() {
        if (locked) return;
        applyThemeColors();
        drawerProfiles.removeAllViews();
        List<Config.Profile> list = config.profiles();
        int active = config.activeIndex();
        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            Config.Profile p = list.get(i);
            TextView tv = new TextView(this);
            boolean isActive = i == active;
            // 이름은 크고 굵게, 주소는 작고 흐리게
            android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
            sb.append(p.label());
            sb.setSpan(new android.text.style.AbsoluteSizeSpan(18, true), 0, sb.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, sb.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int urlStart = sb.length() + 1;
            sb.append("\n").append(p.url());
            sb.setSpan(new android.text.style.AbsoluteSizeSpan(12, true), urlStart, sb.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sb.setSpan(new android.text.style.ForegroundColorSpan(ContextCompat.getColor(this, R.color.ui_text_secondary)), urlStart, sb.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            tv.setTextColor(ContextCompat.getColor(this, R.color.ui_text));
            tv.setText(sb);
            tv.setPadding((int) (16 * d), (int) (12 * d), (int) (16 * d), (int) (12 * d));
            android.util.TypedValue tvv = new android.util.TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tvv, true);
            if (isActive) tv.setBackgroundColor(ContextCompat.getColor(this, R.color.ui_active_bg)); // 현재 사이트는 옅은 파란 배경
            else tv.setBackgroundResource(tvv.resourceId);
            tv.setOnClickListener(v -> {
                drawer.closeDrawers();
                config.setActive(index);
                loadUrl(config.url());
            });
            drawerProfiles.addView(tv);
        }
        drawer.openDrawer(androidx.core.view.GravityCompat.START);
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main, menu);
        showMenuIcons(menu);
        return true;
    }

    /** 오버플로(⋮) 메뉴에서도 항목 아이콘이 보이도록 한다. */
    @android.annotation.SuppressLint("RestrictedApi")
    private static void showMenuIcons(Menu menu) {
        if (menu instanceof androidx.appcompat.view.menu.MenuBuilder) {
            ((androidx.appcompat.view.menu.MenuBuilder) menu).setOptionalIconsVisible(true);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (locked) return true; // 잠금 중에는 메뉴 사용 불가
        int id = item.getItemId();
        if (id == R.id.action_reload) {
            reload();
            return true;
        } else if (id == android.R.id.home) {
            openProfileDrawer();
            return true;
        } else if (id == R.id.action_home) {
            loadUrl(config.url());
            return true;
        } else if (id == R.id.action_settings) {
            openSettings();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
