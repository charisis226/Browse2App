package com.phytoncider.browse2app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 접속 프로필 목록과 앱 공통 설정 저장소 (SharedPreferences). */
public class Config {

    /** 접속 대상 하나. */
    public static class Profile {
        /** 순서·이름이 바뀌어도 변하지 않는 값. 홈 화면 바로가기가 사이트를 찾을 때 쓴다. */
        public String id = newId();
        public String name = "";
        public String scheme = "http";
        public String host = "";
        public String port = "";
        public String path = "";
        /** 사용자가 직접 신뢰하기로 한 서버 인증서의 SHA-256 지문 (없으면 빈 문자열). */
        public String trustedCert = "";

        public String url() {
            UrlUtil.Parsed p = new UrlUtil.Parsed();
            p.scheme = scheme;
            p.host = host;
            p.port = port;
            p.path = path;
            return p.toUrl();
        }

        public String label() {
            if (!name.trim().isEmpty()) return name.trim();
            if (!host.trim().isEmpty()) return host.trim();
            return "(빈 사이트)";
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject()
                    .put("id", id).put("name", name).put("scheme", scheme).put("host", host)
                    .put("port", port).put("path", path).put("trustedCert", trustedCert);
        }

        static Profile fromJson(JSONObject o) {
            Profile p = new Profile();
            String savedId = o.optString("id", "");
            if (savedId.matches("[A-Za-z0-9-]{8,64}")) p.id = savedId;
            p.name = o.optString("name", "");
            p.scheme = o.optString("scheme", "http");
            p.host = o.optString("host", "");
            p.port = o.optString("port", "");
            p.path = o.optString("path", "");
            p.trustedCert = o.optString("trustedCert", "");
            return p;
        }
    }

    private static final String PREFS = "browse2app";
    private final Context app;
    private final SharedPreferences sp;

    public Config(Context ctx) {
        app = ctx.getApplicationContext();
        sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        // 1.3 이하에서 저장한 목록에는 id가 없다. 한 번만 만들어 바로 저장해 둔다.
        if (!sp.getBoolean("idsAssigned", false)) {
            List<Profile> l = profiles();
            if (!l.isEmpty()) saveProfiles(l, activeIndex());
            sp.edit().putBoolean("idsAssigned", true).apply();
        }
    }

    static String newId() {
        return UUID.randomUUID().toString();
    }

    public int indexOfId(String id) {
        List<Profile> l = profiles();
        for (int i = 0; i < l.size(); i++) if (l.get(i).id.equals(id)) return i;
        return -1;
    }

    // ---- 프로필 ----

    public List<Profile> profiles() {
        List<Profile> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(sp.getString("profiles", "[]"));
            for (int i = 0; i < arr.length(); i++) list.add(Profile.fromJson(arr.getJSONObject(i)));
        } catch (JSONException ignored) {
            list.clear();
        }
        return list;
    }

    public int activeIndex() {
        int size = profiles().size();
        int i = sp.getInt("active", 0);
        return (i >= 0 && i < size) ? i : 0;
    }

    public Profile activeProfile() {
        List<Profile> l = profiles();
        return l.isEmpty() ? null : l.get(activeIndex());
    }

    public void saveProfiles(List<Profile> list, int active) {
        JSONArray arr = new JSONArray();
        try {
            for (Profile p : list) arr.put(p.toJson());
        } catch (JSONException ignored) {
            return;
        }
        sp.edit().putString("profiles", arr.toString()).putInt("active", active).apply();
        Shortcuts.sync(app, list); // 이름이 바뀌거나 지워진 사이트를 홈 화면 바로가기에 반영
    }

    public void setActive(int index) {
        sp.edit().putInt("active", index).apply();
    }

    // ---- 백업(내보내기/가져오기) ----

    /** 사이트 목록을 JSON 문자열로 만든다. 비밀값은 포함하지 않는다. */
    public static String exportJson(List<Profile> list) throws JSONException {
        JSONArray arr = new JSONArray();
        for (Profile p : list) arr.put(p.toJson());
        return new JSONObject()
                .put("app", "Browse2App")
                .put("version", 1)
                .put("sites", arr)
                .toString(2);
    }

    /** 내보낸 JSON을 읽어 검증된 사이트 목록으로 돌려준다. 잘못된 항목은 건너뛴다. */
    public static List<Profile> parseImport(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        JSONArray arr = root.has("sites") ? root.getJSONArray("sites") : root.getJSONArray("profiles");
        List<Profile> out = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            Profile p = Profile.fromJson(arr.getJSONObject(i));
            if (!ids.add(p.id)) ids.add(p.id = newId());
            p.name = p.name.trim();
            p.host = p.host.trim();
            // 호스트 칸에 경로·계정·공백 등이 섞인 항목은 거른다.
            if (p.host.isEmpty() || p.host.matches(".*[\\s/@?#\\\\].*")) continue;
            // 보안: 파일로 들어온 인증서 신뢰 정보는 믿지 않고 항상 비운다.
            p.trustedCert = "";
            if (!"https".equals(p.scheme)) p.scheme = "http";
            String port = p.port.trim();
            if (!port.isEmpty()) {
                try {
                    int n = Integer.parseInt(port);
                    if (n < 1 || n > 65535) port = "";
                } catch (NumberFormatException e) {
                    port = "";
                }
            }
            p.port = port;
            p.path = UrlUtil.normalizePath(p.path);
            out.add(p);
        }
        return out;
    }

    public boolean isConfigured() {
        Profile p = activeProfile();
        return p != null && !p.host.trim().isEmpty();
    }

    public String url() {
        Profile p = activeProfile();
        return p == null ? "" : p.url();
    }

    /** 현재 사이트에서 신뢰하기로 한 인증서 지문. 없으면 빈 문자열. */
    public String trustedCert() {
        Profile p = activeProfile();
        return p == null ? "" : p.trustedCert;
    }

    /**
     * 인증서 오류가 났던 바로 그 사이트에 신뢰 지문을 저장한다.
     * 확인 창이 떠 있는 동안 사이트가 지워졌거나 주소가 바뀌었으면 저장하지 않는다.
     */
    public boolean setTrustedCert(String siteId, String host, String fingerprint) {
        List<Profile> l = profiles();
        for (Profile p : l) {
            if (p.id.equals(siteId) && p.host.trim().equalsIgnoreCase(host)) {
                p.trustedCert = fingerprint;
                saveProfiles(l, activeIndex());
                return true;
            }
        }
        return false;
    }

    // ---- 공통 설정 ----

    public boolean keepScreenOn() { return sp.getBoolean("keepScreenOn", false); }
    public boolean fullscreen()   { return sp.getBoolean("fullscreen", false); }
    public boolean biometric()    { return sp.getBoolean("biometric", false); }

    public void saveGlobals(boolean keepScreenOn, boolean fullscreen, boolean biometric) {
        sp.edit()
                .putBoolean("keepScreenOn", keepScreenOn)
                .putBoolean("fullscreen", fullscreen)
                .putBoolean("biometric", biometric)
                .apply();
    }
}
