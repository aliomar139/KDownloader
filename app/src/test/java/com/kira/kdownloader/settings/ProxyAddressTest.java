package com.kira.kdownloader.settings;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ProxyAddressTest {
    private static NetworkSettings proxy(ProxyType type, String host, int port, String username) {
        return new NetworkSettings(NetworkType.ANY, type, host, port, username, false);
    }

    @Test public void isEmptyWhenTheProxyIsOff() {
        assertEquals("", ProxyAddress.from(proxy(ProxyType.DISABLED, "proxy.example.com", 8080, ""), ""));
    }

    @Test public void buildsAnHttpAddress() {
        assertEquals("http://proxy.example.com:8080",
                ProxyAddress.from(proxy(ProxyType.HTTP, "proxy.example.com", 8080, ""), null));
    }

    @Test public void socksResolvesNamesThroughTheProxy() {
        assertEquals("socks5h://127.0.0.1:1080",
                ProxyAddress.from(proxy(ProxyType.SOCKS, "127.0.0.1", 1080, ""), ""));
    }

    @Test public void escapesCredentials() {
        assertEquals("http://al%40ice:p%3A%2F%20w@proxy.example.com:8080",
                ProxyAddress.from(proxy(ProxyType.HTTP, "proxy.example.com", 8080, "al@ice"), "p:/ w"));
    }

    @Test public void refusesAnUnfinishedProxyInsteadOfConnectingDirectly() {
        assertThrows(IllegalArgumentException.class,
                () -> ProxyAddress.from(proxy(ProxyType.HTTP, "", 8080, ""), ""));
        assertThrows(IllegalArgumentException.class,
                () -> ProxyAddress.from(proxy(ProxyType.HTTP, "proxy.example.com", 0, ""), ""));
    }
}
