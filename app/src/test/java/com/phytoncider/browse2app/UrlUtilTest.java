package com.phytoncider.browse2app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class UrlUtilTest {

    private static void split(String in, String scheme, String host, String port, String path) {
        UrlUtil.Parsed p = UrlUtil.parse(UrlUtil.extractUrl(in));
        assertEquals(in + " scheme", scheme, p.scheme);
        assertEquals(in + " host", host, p.host);
        assertEquals(in + " port", port, p.port);
        assertEquals(in + " path", path, p.path);
        assertEquals(in, UrlUtil.Problem.NONE, UrlUtil.check(p));
    }

    @Test
    public void splitsRealAddresses() {
        split("http://nas.example.com:7070/manage", "http", "nas.example.com", "7070", "/manage");
        split("https://192.168.0.31:5175/#/remote", "https", "192.168.0.31", "5175", "/#/remote");
        split("http://192.168.0.31:8000/tablet?max_col=4&max_row=2&showpages=1",
                "http", "192.168.0.31", "8000", "/tablet?max_col=4&max_row=2&showpages=1");
        split("https://my-pc.tail1234.ts.net:7443", "https", "my-pc.tail1234.ts.net", "7443", "");
        split("https://example.com/", "https", "example.com", "", "/");
    }

    @Test
    public void handlesQueryOrFragmentWithoutSlash() {
        split("http://h:8000?x=1", "http", "h", "8000", "?x=1");
        split("http://h#/x", "http", "h", "", "#/x");
        assertEquals("http://h:8000/?x=1", UrlUtil.parse("http://h:8000?x=1").toUrl());
    }

    @Test
    public void handlesMessyInput() {
        split("  HTTPS://Example.com:8443/a \n", "https", "Example.com", "8443", "/a");
        split("접속 주소: http://10.0.0.5:81/x 입니다", "http", "10.0.0.5", "81", "/x");
        split("http://user:p%40ss@10.0.0.5:81/x", "http", "10.0.0.5", "81", "/x");
        split("192.168.0.10:8080/remote", "", "192.168.0.10", "8080", "/remote");
        split("example.com/go?u=http://other/x", "", "example.com", "", "/go?u=http://other/x");
        split("http://example.com/go?u=http://other/x", "http", "example.com", "", "/go?u=http://other/x");
        split("http://[fe80::1]:8080/a", "http", "[fe80::1]", "8080", "/a");
    }

    @Test
    public void reportsProblems() {
        assertEquals(UrlUtil.Problem.EMPTY, UrlUtil.check(UrlUtil.parse("")));
        assertEquals(UrlUtil.Problem.EMPTY, UrlUtil.check(UrlUtil.parse("http://")));
        assertEquals(UrlUtil.Problem.SCHEME, UrlUtil.check(UrlUtil.parse("ftp://h/x")));
        assertEquals(UrlUtil.Problem.PORT, UrlUtil.check(UrlUtil.parse("http://h:99999/")));
        assertEquals(UrlUtil.Problem.PORT, UrlUtil.check(UrlUtil.parse("http://h:abc/")));
        assertEquals(UrlUtil.Problem.HOST, UrlUtil.check(UrlUtil.parse("안녕 하세요")));
    }

    @Test
    public void fieldsStillWinOverNothing() {
        assertEquals("https://h:1/p", UrlUtil.resolve("h", "https", "1", "p").toUrl());
        assertEquals("http://h:2/q", UrlUtil.resolve("http://h:2/q", "https", "1", "p").toUrl());
    }
}
