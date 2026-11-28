package com.phytoncider.browse2app;

import java.util.Locale;

/** 순수 자바 URL 조립/파싱 유틸 (Android 의존성 없음). */
public final class UrlUtil {

    private UrlUtil() {}

    public static final class Parsed {
        public String scheme = ""; // "http" | "https" | ""
        public String host = "";
        public String port = "";
        public String path = "";

        public String toUrl() {
            String h = host.trim();
            if (h.isEmpty()) return "";
            if (h.indexOf(':') >= 0 && !h.startsWith("[")) h = "[" + h + "]"; // 순수 IPv6
            StringBuilder sb = new StringBuilder();
            sb.append(scheme.isEmpty() ? "http" : scheme).append("://").append(h);
            if (!port.trim().isEmpty()) sb.append(':').append(port.trim());
            String p = path.trim();
            if (!p.isEmpty()) {
                if (!p.startsWith("/")) p = "/" + p;
                sb.append(p);
            }
            return sb.toString();
        }
    }

    /** "http://1.2.3.4:8080/remote" 같은 전체 주소도 받아서 분해한다. */
    public static Parsed parse(String input) {
        Parsed p = new Parsed();
        String in = input == null ? "" : input.trim();
        int i = in.indexOf("://");
        if (i >= 0) {
            p.scheme = in.substring(0, i).toLowerCase(Locale.ROOT);
            in = in.substring(i + 3);
        }
        int slash = in.indexOf('/');
        if (slash >= 0) {
            p.path = in.substring(slash);
            in = in.substring(0, slash);
        }
        if (in.startsWith("[")) {
            int e = in.indexOf(']');
            if (e > 0) {
                p.host = in.substring(0, e + 1);
                String rest = in.substring(e + 1);
                if (rest.startsWith(":")) p.port = rest.substring(1);
            } else {
                p.host = in;
            }
        } else {
            int c = in.lastIndexOf(':');
            if (c >= 0 && in.indexOf(':') == c) { // 콜론이 하나일 때만 host:port
                p.host = in.substring(0, c);
                p.port = in.substring(c + 1);
            } else {
                p.host = in; // 순수 IPv6 또는 콜론 없음
            }
        }
        return p;
    }

    /** 입력칸 값들을 합친다. 호스트 칸에 전체 주소를 넣은 경우 그 값이 우선한다. */
    public static Parsed resolve(String hostInput, String selectedScheme, String portInput, String pathInput) {
        Parsed p = parse(hostInput);
        if (!"http".equals(p.scheme) && !"https".equals(p.scheme)) p.scheme = selectedScheme;
        if (p.port.isEmpty()) p.port = portInput == null ? "" : portInput.trim();
        if (p.path.isEmpty()) p.path = pathInput == null ? "" : pathInput.trim();
        p.path = normalizePath(p.path);
        return p;
    }

    /** 추가 주소 앞에 '/'가 없으면 붙인다. 비어 있으면 그대로 비워 둔다. */
    public static String normalizePath(String path) {
        String p = path == null ? "" : path.trim();
        if (p.isEmpty() || p.startsWith("/")) return p;
        return "/" + p;
    }
}
