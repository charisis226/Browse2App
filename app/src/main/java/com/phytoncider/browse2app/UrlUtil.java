package com.phytoncider.browse2app;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 순수 자바 URL 조립/파싱 유틸 (Android 의존성 없음). */
public final class UrlUtil {

    /** 문장 속에 섞여 있는 http(s) 주소를 찾는다. */
    private static final Pattern URL_IN_TEXT =
            Pattern.compile("https?://[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);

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
            sb.append(normalizePath(path));
            return sb.toString();
        }
    }

    /** 붙여넣은 전체 주소를 분해한 결과를 검사한 값. */
    public enum Problem { NONE, EMPTY, SCHEME, HOST, PORT }

    /** "http://1.2.3.4:8080/remote?x=1#/tab" 같은 전체 주소도 받아서 분해한다. */
    public static Parsed parse(String input) {
        Parsed p = new Parsed();
        String in = input == null ? "" : input.trim();

        // '://' 가 경로·쿼리 안에 있는 경우(예: host/go?u=http://x)는 프로토콜이 아니다.
        int i = in.indexOf("://");
        if (i > 0 && i < endOfAuthority(in)) {
            p.scheme = in.substring(0, i).toLowerCase(Locale.ROOT);
            in = in.substring(i + 3);
        } else if (in.startsWith("//")) {
            in = in.substring(2);
        }

        int end = endOfAuthority(in);
        p.path = in.substring(end);
        in = in.substring(0, end);

        int at = in.lastIndexOf('@'); // user:pass@host 의 계정 부분은 저장하지 않는다.
        if (at >= 0) in = in.substring(at + 1);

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

    /** 호스트·포트 부분이 끝나는 위치: 처음 나오는 '/', '?', '#'. 단 "://" 의 '/' 는 건너뛴다. */
    private static int endOfAuthority(String s) {
        int i = s.indexOf("://");
        for (int k = 0; k < s.length(); k++) {
            char ch = s.charAt(k);
            if (ch == '?' || ch == '#') return k;
            if (ch == '/') {
                if (i > 0 && k == i + 1) {
                    k++; // "//" 통과
                    continue;
                }
                return k;
            }
        }
        return s.length();
    }

    /** 메신저 등에서 복사한 글에 주소가 섞여 있으면 주소만 골라낸다. */
    public static String extractUrl(String text) {
        String t = text == null ? "" : text.trim();
        if (!t.matches("(?s).*\\s.*")) return t; // 글이 아니라 주소 하나 (쿼리 속의 다른 주소를 꺼내면 안 된다)
        Matcher m = URL_IN_TEXT.matcher(t);
        return m.find() ? m.group() : t;
    }

    /** 분해한 주소가 사이트로 저장할 수 있는 값인지 확인한다. */
    public static Problem check(Parsed p) {
        if (!p.scheme.isEmpty() && !"http".equals(p.scheme) && !"https".equals(p.scheme)) return Problem.SCHEME;
        String h = p.host.trim();
        if (h.isEmpty()) return Problem.EMPTY;
        if (h.matches(".*[\\s/@?#\\\\<>\"'%].*")) return Problem.HOST;
        if (!p.port.isEmpty() && !isPort(p.port)) return Problem.PORT;
        return Problem.NONE;
    }

    public static boolean isPort(String s) {
        if (!s.matches("[0-9]{1,5}")) return false;
        int n = Integer.parseInt(s);
        return n >= 1 && n <= 65535;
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
