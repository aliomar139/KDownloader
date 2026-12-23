package com.kira.kdownloader.engine;

import com.kira.kdownloader.media.MediaExtensions;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class DownloadOutputSelector {
    private static final Set<String> IGNORED_SUFFIXES = new HashSet<>(Arrays.asList("part", "temp", "tmp", "ytdl"));
    private static final Pattern FORMAT_FRAGMENT = Pattern.compile("\\.f\\d+(?=\\.[^.]+$)", Pattern.CASE_INSENSITIVE);

    private DownloadOutputSelector() {}

    public static File select(List<File> files, FormatSelector.Kind kind) {
        File best = null;
        for (File file : files) {
            String extension = MediaExtensions.of(file.getName());
            boolean supported = kind == FormatSelector.Kind.AUDIO
                    ? MediaExtensions.isAudio(extension) : MediaExtensions.isVideo(extension);
            if (!file.isFile() || IGNORED_SUFFIXES.contains(extension) || !supported) continue;
            if (kind == FormatSelector.Kind.VIDEO && FORMAT_FRAGMENT.matcher(file.getName()).find()) continue;
            if (best == null || compare(file, best, preferredExtension(kind)) > 0) best = file;
        }
        return best;
    }

    private static int compare(File left, File right, String preferred) {
        int result = Boolean.compare(
                MediaExtensions.of(left.getName()).equals(preferred),
                MediaExtensions.of(right.getName()).equals(preferred));
        if (result != 0) return result;
        result = Long.compare(left.lastModified(), right.lastModified());
        return result != 0 ? result : Long.compare(left.length(), right.length());
    }

    private static String preferredExtension(FormatSelector.Kind kind) {
        return kind == FormatSelector.Kind.AUDIO ? "mp3" : "mp4";
    }
}
