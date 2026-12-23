package com.kira.kdownloader.media;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** The file extensions the app treats as audio or video. */
public final class MediaExtensions {
    private static final Set<String> AUDIO = new HashSet<>(Arrays.asList(
            "aac", "flac", "m4a", "mp3", "ogg", "opus", "wav"));
    private static final Set<String> VIDEO = new HashSet<>(Arrays.asList(
            "3gp", "avi", "flv", "m4v", "mkv", "mov", "mp4", "mpeg", "mpg", "ogv", "ts", "webm"));

    private MediaExtensions() {}

    /** The lowercase extension without the dot, or an empty string when there is none. */
    public static String of(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static boolean isAudio(String extension) { return AUDIO.contains(extension); }

    public static boolean isVideo(String extension) { return VIDEO.contains(extension); }
}
