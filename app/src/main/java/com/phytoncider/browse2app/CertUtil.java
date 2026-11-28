package com.phytoncider.browse2app;

import android.net.http.SslCertificate;
import android.os.Bundle;

import java.security.MessageDigest;
import java.util.Locale;

/** 서버 인증서 지문(SHA-256) 계산/비교 유틸. */
public final class CertUtil {

    private CertUtil() {}

    /** 인증서의 SHA-256 지문을 "AB:CD:..." 형식으로 돌려준다. 실패하면 null. */
    public static String sha256(SslCertificate cert) {
        if (cert == null) return null;
        try {
            Bundle b = SslCertificate.saveState(cert);
            byte[] der = b == null ? null : b.getByteArray("x509-certificate");
            if (der == null) return null;
            byte[] d = MessageDigest.getInstance("SHA-256").digest(der);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < d.length; i++) {
                if (i > 0) sb.append(':');
                sb.append(String.format(Locale.ROOT, "%02X", d[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean same(String a, String b) {
        return a != null && b != null && !a.isEmpty() && a.equalsIgnoreCase(b);
    }
}
