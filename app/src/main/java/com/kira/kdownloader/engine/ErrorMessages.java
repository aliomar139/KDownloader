package com.kira.kdownloader.engine;

import java.util.regex.Pattern;

/** Makes yt-dlp's console output fit for a dialog. */
public final class ErrorMessages {
    private static final Pattern EXTRACTOR_TAG = Pattern.compile("^\\[[^\\]]+\\]\\s*");

    private static final Pattern PYTHON_CAUSE = Pattern.compile("\\s*\\(caused by .*\\)\\.?$");

    private ErrorMessages() {}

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
            if (text.isEmpty()) continue;
            if (result.length() > 0) result.append('\n');
            result.append(text);
        }
        return result.length() == 0 ? fallback : result.toString();
    }
}
