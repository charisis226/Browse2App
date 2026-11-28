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

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;

import java.util.ArrayList;
import java.util.List;

public class SettingsActivity extends AppCompatActivity {

    private static final String[] SCHEMES = {"http", "https"};
    static final int AUTHENTICATORS =
            BiometricManager.Authenticators.BIOMETRIC_WEAK
                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL;

    private Config config;
    private List<Config.Profile> profiles;
    private int current;
    private boolean loading;

    private Spinner spinnerProfile, spinnerScheme;
    private ArrayAdapter<String> profileAdapter;
    private EditText editName, editHost, editPort, editPath;
    private CheckBox checkIgnoreSsl, checkKeepScreenOn, checkFullscreen, checkBiometric;
    private TextView textPreview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        config = new Config(this);

        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(config.isConfigured());
        }

        spinnerProfile = findViewById(R.id.spinner_profile);
        spinnerScheme = findViewById(R.id.spinner_scheme);
        editName = findViewById(R.id.edit_name);
        editHost = findViewById(R.id.edit_host);
        editPort = findViewById(R.id.edit_port);
        editPath = findViewById(R.id.edit_path);
        checkIgnoreSsl = findViewById(R.id.check_ignore_ssl);
        checkKeepScreenOn = findViewById(R.id.check_keep_screen_on);
        checkFullscreen = findViewById(R.id.check_fullscreen);
        checkBiometric = findViewById(R.id.check_biometric);
        textPreview = findViewById(R.id.text_preview);

        profiles = config.profiles();
        if (profiles.isEmpty()) {
            Config.Profile first = new Config.Profile();
            first.name = "프로필 1";
            profiles.add(first);
        }
        current = Math.min(config.activeIndex(), profiles.size() - 1);

        spinnerScheme.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, SCHEMES));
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
                if (loading || pos == current) return;
                commitFields();
                if (pos >= profiles.size()) {
                    Config.Profile np = new Config.Profile();
                    np.name = "프로필 " + (profiles.size() + 1);
                    profiles.add(np);
                    current = profiles.size() - 1;
                } else {
                    current = pos;
                }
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
        editHost.addTextChangedListener(watcher);
        editPort.addTextChangedListener(watcher);
        editPath.addTextChangedListener(watcher);
        spinnerScheme.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { updatePreview(); }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });

        findViewById(R.id.btn_delete).setOnClickListener(v -> deleteCurrent());
        findViewById(R.id.btn_save).setOnClickListener(v -> save());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { leave(); }
        });
    }

    private void refreshProfileSpinner() {
        loading = true;
        profileAdapter.clear();
        for (Config.Profile p : profiles) profileAdapter.add(p.label());
        profileAdapter.add(getString(R.string.profile_add));
        profileAdapter.notifyDataSetChanged();
        spinnerProfile.setSelection(current);
        loading = false;
    }

    private void loadFields() {
        Config.Profile p = profiles.get(current);
        editName.setText(p.name);
        spinnerScheme.setSelection("https".equals(p.scheme) ? 1 : 0);
        editHost.setText(p.host);
        editPort.setText(p.port);
        editPath.setText(p.path);
        checkIgnoreSsl.setChecked(p.ignoreSsl);
        updatePreview();
    }

    private UrlUtil.Parsed resolve() {
        return UrlUtil.resolve(
                editHost.getText().toString(),
                SCHEMES[spinnerScheme.getSelectedItemPosition()],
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
        p.ignoreSsl = checkIgnoreSsl.isChecked();
    }

    private void updatePreview() {
        String url = resolve().toUrl();
        textPreview.setText(url.isEmpty() ? "-" : url);
    }

    private void deleteCurrent() {
        if (profiles.size() <= 1) {
            Toast.makeText(this, R.string.err_last_profile, Toast.LENGTH_SHORT).show();
            return;
        }
        profiles.remove(current);
        current = Math.max(0, current - 1);
        refreshProfileSpinner();
        loadFields();
    }

    private void save() {
        commitFields();
        Config.Profile cur = profiles.get(current);
        if (cur.host.isEmpty()) {
            editHost.setError(getString(R.string.err_host_empty));
            return;
        }
        if (!cur.port.isEmpty()) {
            int n;
            try {
                n = Integer.parseInt(cur.port);
            } catch (NumberFormatException e) {
                n = -1;
            }
            if (n < 1 || n > 65535) {
                editPort.setError(getString(R.string.err_port_range));
                return;
            }
        }
        if (checkBiometric.isChecked()
                && BiometricManager.from(this).canAuthenticate(AUTHENTICATORS)
                != BiometricManager.BIOMETRIC_SUCCESS) {
            checkBiometric.setChecked(false);
            Toast.makeText(this, R.string.err_no_lock, Toast.LENGTH_LONG).show();
            return;
        }

        // 호스트가 비어 있는 다른 프로필은 정리한다.
        List<Config.Profile> cleaned = new ArrayList<>();
        for (Config.Profile p : profiles) {
            if (p == cur || !p.host.isEmpty()) cleaned.add(p);
        }
        config.saveProfiles(cleaned, cleaned.indexOf(cur));
        config.saveGlobals(checkKeepScreenOn.isChecked(), checkFullscreen.isChecked(),
                checkBiometric.isChecked());
        finish();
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
