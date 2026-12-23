package com.kira.kdownloader.engine;

import java.util.Locale;
import java.util.regex.Pattern;

/** Makes yt-dlp's console output fit for a dialog. */
public final class ErrorMessages {
    private static final Pattern EXTRACTOR_TAG = Pattern.compile("^\\[[^\\]]+\\]\\s*");

    private static final Pattern PYTHON_CAUSE = Pattern.compile("\\s*\\(caused by .*$");

    private static final Pattern BUG_REPORT = Pattern.compile("[;.]?\\s*please report this issue on .*$",
            Pattern.CASE_INSENSITIVE);

    private ErrorMessages() {}

    /** Says in plain words what went wrong when the reason is a common one, else cleans the output. */
    public static String explain(String output, String fallback) {
        String lower = output == null ? "" : output.toLowerCase(Locale.ROOT);
        if (lower.contains("certificate_verify_failed")) {
            return "The connection to this site is not secure, so it was stopped. "
                    + "Check the address, or try another network.";
        }
        if (containsAny(lower, "failed to resolve", "getaddrinfo", "no address associated",
                "name or service not known", "temporary failure in name resolution")) {
            return "Could not find this site. Check the address and your internet connection.";
        }
        if (containsAny(lower, "timed out", "network is unreachable", "connection refused", "connection reset")) {
            return "Could not connect to this site. Check your internet connection and try again.";
        }
        if (lower.contains("unsupported url")) {
            return "No video or audio was found at this link, or the site is not supported.";
        }
        return clean(output, fallback);
    }

    private static boolean containsAny(String text, String... parts) {
        for (String part : parts) if (text.contains(part)) return true;
        return false;
    }

    /** Drops warnings and console prefixes. Falls back when nothing useful is left. */
    public static String clean(String output, String fallback) {
        if (output == null) return fallback;
        StringBuilder result = new StringBuilder();
        boolean inWarning = false;
        for (String line : output.split("\\R")) {
            if (line.trim().isEmpty()) continue;
            if (line.startsWith("WARNING:")) {
                inWarning = true;
                continue;
            }
            // yt-dlp indents the rest of a multi-line warning.
            if (inWarning && Character.isWhitespace(line.charAt(0))) continue;
            inWarning = false;

            String text = line.trim();
            if (text.startsWith("ERROR:")) text = text.substring("ERROR:".length()).trim();
            text = EXTRACTOR_TAG.matcher(text).replaceFirst("");
            text = PYTHON_CAUSE.matcher(text).replaceFirst("");
            text = BUG_REPORT.matcher(text).replaceFirst("");
            if (text.isEmpty()) continue;
            if (result.length() > 0) result.append('\n');
            result.append(text);
        }
        return result.length() == 0 ? fallback : result.toString();
    }
}
