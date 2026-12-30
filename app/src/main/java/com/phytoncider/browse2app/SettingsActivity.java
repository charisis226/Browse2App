package com.phytoncider.browse2app;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import android.net.Uri;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private static final int MAX_IMPORT_BYTES = 1024 * 1024;
    static final int AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK
                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL;

    private Config config;
    private List<Config.Profile> profiles;
    private int current;
    private boolean loading;

    private Spinner spinnerProfile;
    private ArrayAdapter<String> profileAdapter;
    private EditText editName, editHost, editPort, editPath;
    private CheckBox checkHttps, checkKeepScreenOn, checkFullscreen, checkBiometric;
    private TextView textPreview, textCert;
    private android.widget.Button btnClearCert;

    private Config.Profile activeRef;
    private android.widget.Button btnPing;
    private TextView textPing;
    private final java.util.concurrent.ExecutorService netExecutor =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String> exportLauncher;
    private ActivityResultLauncher<String[]> importLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        EdgeInsets.apply(this);
        setSupportActionBar(findViewById(R.id.toolbar));
        config = new Config(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(config.isConfigured());
        }

        spinnerProfile = findViewById(R.id.spinner_profile);
        checkHttps = findViewById(R.id.check_https);
        editName = findViewById(R.id.edit_name);
        editHost = findViewById(R.id.edit_host);
        editPort = findViewById(R.id.edit_port);
        editPath = findViewById(R.id.edit_path);
        textCert = findViewById(R.id.text_cert);
        btnPing = findViewById(R.id.btn_ping);
        textPing = findViewById(R.id.text_ping);
        btnClearCert = findViewById(R.id.btn_clear_cert);
        checkKeepScreenOn = findViewById(R.id.check_keep_screen_on);
        checkFullscreen = findViewById(R.id.check_fullscreen);
        checkBiometric = findViewById(R.id.check_biometric);
        textPreview = findViewById(R.id.text_preview);

        profiles = config.profiles();
        if (profiles.isEmpty()) {
            Config.Profile first = new Config.Profile();
            first.name = "사이트 1";
            profiles.add(first);
        }
        current = Math.min(config.activeIndex(), profiles.size() - 1);
        activeRef = profiles.get(current); // '저장'만 눌렀을 때 접속 중인 사이트를 유지하기 위해 기억

        profileAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new ArrayList<>());
        spinnerProfile.setAdapter(profileAdapter);

        checkKeepScreenOn.setChecked(config.keepScreenOn());
        checkFullscreen.setChecked(config.fullscreen());
        checkBiometric.setChecked(config.biometric());

        refreshProfileSpinner();
        loadFields();

        spinnerProfile.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (loading || pos == current || pos >= profiles.size()) return;
                commitFields();
                current = pos;
                refreshProfileSpinner();
                loadFields();
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { updatePreview(); }
        };
        // 주소 칸에 전체 주소를 바로 붙여넣어도 각 칸으로 나눈다. (한 글자씩 입력 중일 때는 건드리지 않는다.)
        editHost.addTextChangedListener(new TextWatcher() {
            private boolean pasted;
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                pasted = count - before > 6;
            }
            @Override public void afterTextChanged(Editable s) {
                if (!pasted || s.toString().indexOf("://") < 0) return;
                UrlUtil.Parsed p = UrlUtil.parse(UrlUtil.extractUrl(s.toString()));
                if (UrlUtil.check(p) == UrlUtil.Problem.NONE) editHost.post(() -> fillAddress(p));
            }
        });
        editHost.addTextChangedListener(watcher);
        editPort.addTextChangedListener(watcher);
        editPath.addTextChangedListener(watcher);
        checkHttps.setOnCheckedChangeListener((b, checked) -> updatePreview());

        btnClearCert.setOnClickListener(v -> {
            profiles.get(current).trustedCert = "";
            showCert(profiles.get(current));
        });
        btnPing.setOnClickListener(v -> runPing());
        findViewById(R.id.btn_add).setOnClickListener(v -> addSite());
        findViewById(R.id.btn_paste_url).setOnClickListener(v -> showPasteDialog());
        findViewById(R.id.btn_copy_url).setOnClickListener(v -> copyUrl());
        findViewById(R.id.btn_pin).setOnClickListener(v -> {
            // 바로가기는 저장된 사이트를 가리키므로 먼저 저장한다.
            if (save(false)) Shortcuts.requestPin(this, profiles.get(current));
        });
        findViewById(R.id.btn_delete).setOnClickListener(v -> deleteCurrent());

        exportLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"), this::doExport);
        importLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(), this::doImport);
        findViewById(R.id.btn_export).setOnClickListener(v -> {
            commitFields();
            exportLauncher.launch("browse2app-sites.json");
        });
        findViewById(R.id.btn_import).setOnClickListener(v ->
                importLauncher.launch(new String[]{"application/json", "text/plain", "*/*"}));
        findViewById(R.id.btn_save).setOnClickListener(v -> save(false));
        findViewById(R.id.btn_save_connect).setOnClickListener(v -> save(true));

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { leave(); }
        });
    }

    private void refreshProfileSpinner() {
        loading = true;
        profileAdapter.clear();
        for (Config.Profile p : profiles) profileAdapter.add(p.label());
        profileAdapter.notifyDataSetChanged();
        spinnerProfile.setSelection(current);
        loading = false;
    }

    private void loadFields() {
        Config.Profile p = profiles.get(current);
        editName.setText(p.name);
        checkHttps.setChecked("https".equals(p.scheme));
        editHost.setText(p.host);
        editPort.setText(p.port);
        editPath.setText(p.path);
        showCert(p);
        updatePreview();
    }

    private UrlUtil.Parsed resolve() {
        return UrlUtil.resolve(
                editHost.getText().toString(),
                checkHttps.isChecked() ? "https" : "http",
                editPort.getText().toString(),
                editPath.getText().toString());
    }

    /** 입력칸 내용을 현재 프로필에 반영한다 (검증 없음). */
    private void commitFields() {
        UrlUtil.Parsed r = resolve();
        Config.Profile p = profiles.get(current);
        p.name = editName.getText().toString().trim();
        p.scheme = r.scheme;
        p.host = r.host.trim();
        p.port = r.port;
        p.path = r.path;
    }

    /** 나뉜 주소를 각 입력칸에 넣는다. 주소에 없는 포트·추가 주소는 비워서 이전 값이 섞이지 않게 한다. */
    private void fillAddress(UrlUtil.Parsed p) {
        if (!p.scheme.isEmpty()) checkHttps.setChecked("https".equals(p.scheme));
        editHost.setText(p.host);
        editPort.setText(p.port);
        editPath.setText(UrlUtil.normalizePath(p.path));
        textPing.setVisibility(View.GONE);
    }

    private void showPasteDialog() {
        View form = getLayoutInflater().inflate(R.layout.dialog_url, null);
        EditText input = form.findViewById(R.id.edit_full_url);
        TextView result = form.findViewById(R.id.text_split);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(R.string.paste_title)
                .setView(form)
                .setPositiveButton(R.string.paste_apply, (d, w) -> fillAddress(parseInput(input)))
                .setNegativeButton(R.string.import_cancel, null);
        // 이미 주소가 있는 사이트를 실수로 덮어쓰지 않도록 새 사이트로 넣는 길도 준다.
        boolean canAddNew = !editHost.getText().toString().trim().isEmpty();
        if (canAddNew) {
            b.setNeutralButton(R.string.paste_apply_new, (d, w) -> {
                UrlUtil.Parsed p = parseInput(input);
                addSite();
                editName.setText(p.host);
                fillAddress(p);
            });
        }
        AlertDialog dialog = b.create();
        dialog.show();

        Runnable refresh = () -> {
            UrlUtil.Parsed p = parseInput(input);
            UrlUtil.Problem problem = UrlUtil.check(p);
            boolean ok = problem == UrlUtil.Problem.NONE;
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(ok);
            if (canAddNew) dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(ok);
            result.setText(describe(p, problem));
        };
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { refresh.run(); }
        });
        String copied = clipboardText();
        if (copied.contains("://") && UrlUtil.check(UrlUtil.parse(UrlUtil.extractUrl(copied))) == UrlUtil.Problem.NONE) {
            input.setText(UrlUtil.extractUrl(copied));
            input.setSelection(input.length());
        }
        refresh.run();
    }

    private static UrlUtil.Parsed parseInput(EditText input) {
        return UrlUtil.parse(UrlUtil.extractUrl(input.getText().toString()));
    }

    private String describe(UrlUtil.Parsed p, UrlUtil.Problem problem) {
        switch (problem) {
            case EMPTY: return getString(R.string.paste_err_empty);
            case SCHEME: return getString(R.string.paste_err_scheme);
            case HOST: return getString(R.string.paste_err_host);
            case PORT: return getString(R.string.err_port_range);
            default: break;
        }
        String scheme = p.scheme.isEmpty() ? (checkHttps.isChecked() ? "https" : "http") : p.scheme;
        return getString(R.string.paste_result,
                p.scheme.isEmpty() ? getString(R.string.paste_scheme_kept, scheme) : scheme,
                p.host,
                p.port.isEmpty() ? getString(R.string.paste_port_default, "https".equals(scheme) ? 443 : 80) : p.port,
                p.path.isEmpty() ? getString(R.string.paste_path_none) : UrlUtil.normalizePath(p.path));
    }

    private String clipboardText() {
        android.content.ClipData clip = clipboard().getPrimaryClip();
        if (clip == null || clip.getItemCount() == 0) return "";
        CharSequence t = clip.getItemAt(0).getText();
        return t == null ? "" : t.toString();
    }

    private android.content.ClipboardManager clipboard() {
        return (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
    }

    private void copyUrl() {
        String url = resolve().toUrl();
        if (url.isEmpty()) {
            editHost.setError(getString(R.string.err_host_empty));
            return;
        }
        clipboard().setPrimaryClip(android.content.ClipData.newPlainText("URL", url));
        // Android 13부터는 시스템이 복사 확인을 직접 보여 준다.
        if (android.os.Build.VERSION.SDK_INT < 33) {
            Toast.makeText(this, R.string.copied_toast, Toast.LENGTH_SHORT).show();
        }
    }

    /** IP/도메인 칸의 값으로 주소 확인, ping, 포트 연결을 차례로 확인해 결과를 보여 준다. */
    private void runPing() {
        UrlUtil.Parsed r = resolve();
        String host = r.host.trim();
        if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
        if (host.isEmpty()) {
            editHost.setError(getString(R.string.err_host_empty));
            return;
        }
        int port;
        try {
            port = r.port.trim().isEmpty()
                    ? ("https".equals(r.scheme) ? 443 : 80)
                    : Integer.parseInt(r.port.trim());
        } catch (NumberFormatException e) {
            editPort.setError(getString(R.string.err_port_range));
            return;
        }
        if (port < 1 || port > 65535) {
            editPort.setError(getString(R.string.err_port_range));
            return;
        }

        final String h = host;
        final int p = port;
        btnPing.setEnabled(false);
        textPing.setVisibility(View.VISIBLE);
        textPing.setText(R.string.ping_checking);
        netExecutor.execute(() -> {
            NetCheck.Result res = NetCheck.run(h, p);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                textPing.setText(formatPing(res, p));
                btnPing.setEnabled(true);
            });
        });
    }

    private CharSequence formatPing(NetCheck.Result res, int port) {
        int ok = androidx.core.content.ContextCompat.getColor(this, R.color.status_ok);
        int warn = androidx.core.content.ContextCompat.getColor(this, R.color.status_warn);
        int err = androidx.core.content.ContextCompat.getColor(this, R.color.status_err);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();

        if (!res.dnsOk) {
            appendLine(sb, getString(R.string.ping_dns_fail), err, true);
            return sb;
        }
        appendLine(sb, getString(R.string.ping_dns_ok, res.ip, res.dnsMs), ok, false);
        if (res.pingMs >= 0) {
            appendLine(sb, getString(R.string.ping_icmp_ok,
                    String.format(java.util.Locale.ROOT, "%.1f", res.pingMs)), ok, false);
        } else {
            appendLine(sb, getString(R.string.ping_icmp_none), warn, false);
        }
        if (res.tcpOk) {
            appendLine(sb, getString(R.string.ping_tcp_ok, port, res.tcpMs), ok, true);
        } else if ("timeout".equals(res.tcpError)) {
            appendLine(sb, getString(R.string.ping_tcp_timeout, port), err, true);
        } else if ("refused".equals(res.tcpError)) {
            appendLine(sb, getString(R.string.ping_tcp_refused, port), err, true);
        } else {
            appendLine(sb, getString(R.string.ping_tcp_error, port), err, true);
        }
        return sb;
    }

    private static void appendLine(android.text.SpannableStringBuilder sb, String text, int color, boolean bold) {
        if (sb.length() > 0) sb.append("\n");
        int start = sb.length();
        sb.append(text);
        sb.setSpan(new android.text.style.ForegroundColorSpan(color), start, sb.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), start, sb.length(),
                    android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    @Override
    protected void onDestroy() {
        netExecutor.shutdownNow();
        super.onDestroy();
    }

    /** 새 사이트를 목록 끝에 만들고 바로 편집할 수 있게 한다. */
    private void addSite() {
        commitFields();
        Config.Profile np = new Config.Profile();
        np.name = "사이트 " + (profiles.size() + 1);
        profiles.add(np);
        current = profiles.size() - 1;
        refreshProfileSpinner();
        loadFields();
        textPing.setVisibility(View.GONE);
        editName.requestFocus();
        editName.selectAll();
    }

    private void showCert(Config.Profile p) {
        boolean has = !p.trustedCert.isEmpty();
        textCert.setText(has ? getString(R.string.cert_trusted, p.trustedCert)
                : getString(R.string.cert_none));
        btnClearCert.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private void updatePreview() {
        String url = resolve().toUrl();
        textPreview.setText(url.isEmpty() ? "-" : url);
    }

    private void doExport(Uri uri) {
        if (uri == null) return;
        List<Config.Profile> toExport = new ArrayList<>();
        for (Config.Profile p : profiles) {
            if (!p.host.trim().isEmpty()) toExport.add(p);
        }
        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            if (os == null) throw new IOException("no stream");
            os.write(Config.exportJson(toExport).getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, getString(R.string.export_done, toExport.size()),
                    Toast.LENGTH_SHORT).show();
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.export_fail, Toast.LENGTH_LONG).show();
        }
    }

    private void doImport(Uri uri) {
        if (uri == null) return;
        final List<Config.Profile> imported;
        try (InputStream is = getContentResolver().openInputStream(uri)) {
            if (is == null) throw new IOException("no stream");
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > MAX_IMPORT_BYTES) throw new IOException("too large");
            }
            imported = Config.parseImport(new String(bos.toByteArray(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.import_fail, Toast.LENGTH_LONG).show();
            return;
        }
        if (imported.isEmpty()) {
            Toast.makeText(this, R.string.import_fail, Toast.LENGTH_LONG).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.import_confirm_title)
                .setMessage(getString(R.string.import_confirm_msg, imported.size()))
                .setPositiveButton(R.string.import_replace, (d, w) -> {
                    profiles = imported;
                    current = 0;
                    activeRef = profiles.get(0);
                    config.saveProfiles(profiles, 0);
                    refreshProfileSpinner();
                    loadFields();
                    Toast.makeText(this, getString(R.string.import_done, imported.size()),
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.import_cancel, null)
                .show();
    }

    private void deleteCurrent() {
        if (profiles.size() <= 1) {
            Toast.makeText(this, R.string.err_last_profile, Toast.LENGTH_SHORT).show();
            return;
        }
        final Config.Profile target = profiles.get(current);
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_title)
                .setMessage(getString(R.string.delete_msg, target.label()))
                .setPositiveButton(R.string.btn_delete, (d, w) -> {
                    profiles.remove(target);
                    current = Math.max(0, Math.min(current, profiles.size() - 1));
                    persistAfterDelete();
                    refreshProfileSpinner();
                    loadFields();
                    Toast.makeText(this, R.string.deleted_toast, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.import_cancel, null)
                .show();
    }

    /** 삭제는 확인 후 바로 저장한다. (다른 입력칸의 편집 내용은 건드리지 않는다.) */
    private void persistAfterDelete() {
        List<Config.Profile> kept = new ArrayList<>();
        for (Config.Profile p : profiles) {
            if (!p.host.isEmpty()) kept.add(p);
        }
        if (kept.isEmpty()) return; // 저장된 사이트가 하나도 없으면 그대로 둔다
        int idx = kept.indexOf(activeRef);
        if (idx < 0) {
            idx = 0;
            activeRef = kept.get(0);
        }
        config.saveProfiles(kept, idx);
    }

    /**
     * 저장한다. connect가 true면 지금 편집한 사이트로 접속하고 메인 화면으로 돌아가며,
     * false면 접속 중인 사이트는 그대로 두고 이 화면에 머문다. 저장했으면 true.
     */
    private boolean save(boolean connect) {
        commitFields();
        Config.Profile cur = profiles.get(current);
        if (cur.host.isEmpty()) {
            editHost.setError(getString(R.string.err_host_empty));
            return false;
        }
        if (!cur.port.isEmpty() && !UrlUtil.isPort(cur.port)) {
            editPort.setError(getString(R.string.err_port_range));
            return false;
        }
        if (checkBiometric.isChecked()
                && BiometricManager.from(this).canAuthenticate(AUTHENTICATORS)
                != BiometricManager.BIOMETRIC_SUCCESS) {
            checkBiometric.setChecked(false);
            Toast.makeText(this, R.string.err_no_lock, Toast.LENGTH_LONG).show();
            return false;
        }

        // 호스트가 비어 있는 다른 프로필은 정리한다.
        List<Config.Profile> cleaned = new ArrayList<>();
        for (Config.Profile p : profiles) {
            if (p == cur || !p.host.isEmpty()) cleaned.add(p);
        }
        Config.Profile target = connect ? cur : activeRef;
        int activeIdx = cleaned.indexOf(target);
        if (activeIdx < 0) activeIdx = 0; // 접속 중이던 사이트를 지운 경우
        config.saveProfiles(cleaned, activeIdx);
        config.saveGlobals(checkKeepScreenOn.isChecked(), checkFullscreen.isChecked(),
                checkBiometric.isChecked());
        if (connect) {
            finish();
        } else {
            profiles = cleaned;
            current = cleaned.indexOf(cur);
            activeRef = cleaned.get(activeIdx);
            refreshProfileSpinner();
            Toast.makeText(this, R.string.saved_toast, Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    /** 설정이 아직 없으면 앱을 종료하고, 있으면 이전 화면으로 돌아간다. */
    private void leave() {
        if (config.isConfigured()) finish();
        else finishAffinity();
    }

    @Override
    public boolean onSupportNavigateUp() {
        leave();
        return true;
    }
}
