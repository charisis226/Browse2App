package com.phytoncider.browse2app;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 설정 화면의 "연결 확인"에서 쓰는 점검: 주소 확인(DNS), ping, 포트 연결. 반드시 백그라운드 스레드에서 호출한다. */
final class NetCheck {

    static final class Result {
        boolean dnsOk;
        String ip = "";
        long dnsMs;
        /** ping 응답 시간(ms). 응답이 없으면 -1 (서버나 공유기가 ping을 막은 경우도 포함). */
        double pingMs = -1;
        boolean tcpOk;
        long tcpMs;
        String tcpError = "";
    }

    private static final Pattern PING_TIME = Pattern.compile("time[=<]\\s*([0-9.]+)\\s*ms");

    private NetCheck() {}

    static Result run(String host, int port) {
        Result r = new Result();

        long t0 = System.nanoTime();
        InetAddress addr;
        try {
            addr = InetAddress.getByName(host);
        } catch (Exception e) {
            r.tcpError = "dns";
            return r;
        }
        r.dnsOk = true;
        r.ip = addr.getHostAddress();
        r.dnsMs = (System.nanoTime() - t0) / 1_000_000;

        r.pingMs = ping(addr);

        long t1 = System.nanoTime();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(addr, port), 3000);
            r.tcpOk = true;
            r.tcpMs = (System.nanoTime() - t1) / 1_000_000;
        } catch (java.net.SocketTimeoutException e) {
            r.tcpError = "timeout";
        } catch (java.net.ConnectException e) {
            r.tcpError = "refused";
        } catch (Exception e) {
            r.tcpError = "error";
        }
        return r;
    }

    /** 시스템 ping 명령으로 1회 확인한다. 쉘을 거치지 않고 인자 배열로 실행하며, 주소는 DNS 결과(IP 문자열)만 쓴다. */
    private static double ping(InetAddress addr) {
        Process p = null;
        try {
            String bin = addr instanceof Inet6Address ? "/system/bin/ping6" : "/system/bin/ping";
            p = new ProcessBuilder(bin, "-c", "1", "-W", "2", addr.getHostAddress())
                    .redirectErrorStream(true).start();

            long deadline = System.currentTimeMillis() + 4500;
            while (System.currentTimeMillis() < deadline) {
                try {
                    p.exitValue();
                    break;
                } catch (IllegalThreadStateException running) {
                    Thread.sleep(50);
                }
            }
            try {
                p.exitValue();
            } catch (IllegalThreadStateException still) {
                return -1; // 시간 초과
            }

            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    Matcher m = PING_TIME.matcher(line);
                    if (m.find()) return Double.parseDouble(m.group(1));
                }
            }
            return -1;
        } catch (Exception e) {
            return -1;
        } finally {
            if (p != null) p.destroy();
        }
    }
}
