package com.kira.kdownloader.settings;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Turns the proxy settings into the address yt-dlp expects. */
public final class ProxyAddress {
    private ProxyAddress() {}

    /**
     * @return the proxy address, or an empty string when the proxy is off
     * @throws IllegalArgumentException when the proxy is on but unusable. Callers must stop rather
     *         than connect directly, because the user asked not to be seen without the proxy.
     */
    public static String from(NetworkSettings network, String password) {
        ProxyType type = network.getProxyType();
        if (type == ProxyType.DISABLED) return "";

        String secret = password == null ? "" : password;
        ProxyValidator.Result result = ProxyValidator.validate(type, network.getProxyHost(),
                network.getProxyPort(), network.getProxyUsername(), secret);
        if (result instanceof ProxyValidator.Result.Invalid) {
            throw new IllegalArgumentException("The proxy is on but not set up. "
                    + ((ProxyValidator.Result.Invalid) result).getReason());
        }

        StringBuilder address = new StringBuilder();
        // socks5h also sends host name lookups through the proxy; plain socks5 would leak them.
        address.append(type == ProxyType.SOCKS ? "socks5h://" : "http://");
        String username = network.getProxyUsername().trim();
        if (!username.isEmpty()) {
            address.append(encode(username));
            if (!secret.isEmpty()) address.append(':').append(encode(secret));
            address.append('@');
        }
        return address.append(network.getProxyHost().trim())
                .append(':').append(network.getProxyPort()).toString();
    }

    private static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException impossible) {
            throw new AssertionError(impossible);
        }
    }
}
