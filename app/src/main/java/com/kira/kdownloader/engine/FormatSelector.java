package com.kira.kdownloader.engine;

import androidx.annotation.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class FormatSelector {
    public static final String FALLBACK_VIDEO_SELECTOR = "bestvideo*+bestaudio/best";
    private static final int[] STANDARD_QUALITIES = {2160, 1440, 1080, 720, 480, 360};
    private static final int[] OFFERED_QUALITIES = {1080, 720, 480, 360};
    private static final double SIZE_TOLERANCE = 0.05;
    private static final Set<String> SINGLE_QUALITY_HOSTS = new HashSet<>(Arrays.asList(
            "instagram.com", "instagr.am", "tiktok.com", "tiktokv.com", "douyin.com",
            "facebook.com", "fb.com", "fb.watch"));

    private static final Set<String> VIDEO_EXTENSIONS = new HashSet<>(Arrays.asList(
            "mp4", "m4v", "webm", "mkv", "mov", "ogv", "avi", "flv", "3gp", "mpg", "mpeg", "ts"));

    /** Android has no player for these, so they are only used when a site has nothing else. */
    private static final Set<String> UNPLAYABLE_EXTENSIONS = new HashSet<>(Arrays.asList("ogv", "flv"));

    public enum Kind { VIDEO, AUDIO }

    private FormatSelector() {}

    public static List<DownloadChoice> choices(List<FormatInput> formats) { return choices(formats, ""); }

    public static List<DownloadChoice> choices(List<FormatInput> formats, String sourceUrl) {
        if (usesSingleVideoQuality(sourceUrl)) {
            return singleQualityChoices(formats);
        }
        Long audioBytes = bestAudioBytes(formats);
        List<DownloadChoice> result = new ArrayList<>();
        for (int quality : OFFERED_QUALITIES) {
            FormatInput best = bestAtQuality(formats, quality);
            if (best == null) continue;
            // Cap by the real height: a widescreen "1080p" stream is only about 800 lines tall.
            int height = best.getHeight();
            result.add(new DownloadChoice(
                    quality + "p", Kind.VIDEO,
                    "bestvideo[height<=" + height + "]+bestaudio/best[height<=" + height + "]",
                    null, Collections.emptyMap(), videoBytes(formats, height, audioBytes)));
        }
        // Never hide the video just because its size is unusual or unknown.
        if (result.isEmpty()) return singleQualityChoices(formats);
        result.add(audioChoice(audioBytes));
        return result;
    }

    /**
     * The video that fits a preferred quality: the best one within the limit, or the smallest when
     * all are above it.
     *
     * @param choices ordered from best to smallest
     */
    @Nullable public static DownloadChoice preferredVideo(List<DownloadChoice> choices, int maxLines) {
        DownloadChoice smallest = null;
        for (DownloadChoice choice : choices) {
            if (choice.getKind() != Kind.VIDEO) continue;
            if (linesOf(choice) <= maxLines) return choice;
            smallest = choice;
        }
        return smallest;
    }

    private static int linesOf(DownloadChoice choice) {
        String label = choice.getLabel();
        try {
            return Integer.parseInt(label.substring(0, Math.max(0, label.length() - 1)));
        } catch (NumberFormatException unknownSize) {
            return 0;
        }
    }

    private static FormatInput bestAtQuality(List<FormatInput> formats, int quality) {
        FormatInput best = null;
        for (FormatInput format : formats) {
            if (!hasVideo(format) || format.getHeight() == null || standardQuality(format) != quality
                    || UNPLAYABLE_EXTENSIONS.contains(format.getExt())) continue;
            if (best == null || format.getHeight() > best.getHeight()) best = format;
        }
        return best;
    }

    /** The "720p" style name people know, or 0 when the video is smaller than any of them. */
    private static int standardQuality(FormatInput format) {
        int lines = equivalentLines(format);
        for (int quality : STANDARD_QUALITIES) {
            if (lines >= quality * (1 - SIZE_TOLERANCE)) return quality;
        }
        return 0;
    }

    /**
     * Height of the 16:9 frame this video would fill. Widescreen films are shorter than that frame
     * and vertical videos are taller, so the height alone does not say how sharp a video is.
     */
    private static int equivalentLines(FormatInput format) {
        if (format.getWidth() == null) return format.getHeight();
        int shortSide = Math.min(format.getWidth(), format.getHeight());
        int longSide = Math.max(format.getWidth(), format.getHeight());
        return Math.max(shortSide, Math.round(longSide * 9f / 16f));
    }

    static boolean usesSingleVideoQuality(String sourceUrl) {
        try {
            String host = new URI(sourceUrl.trim()).getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.ROOT);
            for (String root : SINGLE_QUALITY_HOSTS) {
                if (host.equals(root) || host.endsWith("." + root)) return true;
            }
        } catch (Exception ignored) {
            return false;
        }
        return false;
    }

    private static Long bestAudioBytes(List<FormatInput> formats) {
        Long best = null;
        for (FormatInput format : formats) {
            Long size = format.getFilesize();
            if (hasAudio(format) && !hasVideo(format) && size != null && (best == null || size > best)) best = size;
        }
        return best;
    }

    private static Long videoBytes(List<FormatInput> formats, int height, Long audioBytes) {
        Long videoBytes = null;
        boolean alreadyMuxed = false;
        for (FormatInput format : formats) {
            if (!hasVideo(format) || format.getHeight() == null || format.getHeight() != height) continue;
            alreadyMuxed |= hasAudio(format);
            Long size = format.getFilesize();
            if (size != null && (videoBytes == null || size > videoBytes)) videoBytes = size;
        }
        if (videoBytes == null || alreadyMuxed) return videoBytes;
        return videoBytes + (audioBytes == null ? 0 : audioBytes);
    }

    private static List<DownloadChoice> singleQualityChoices(List<FormatInput> formats) {
        Long audioBytes = bestAudioBytes(formats);
        FormatInput bestVideo = null;
        for (FormatInput candidate : formats) {
            if (hasVideo(candidate) && (bestVideo == null || compareVideo(candidate, bestVideo) >= 0)) {
                bestVideo = candidate;
            }
        }

        List<DownloadChoice> choices = new ArrayList<>();
        if (bestVideo != null) {
            Integer height = bestVideo.getHeight();
            Long videoBytes = bestVideo.getFilesize();
            Long estimatedBytes = videoBytes == null ? null
                    : videoBytes + (hasAudio(bestVideo) || audioBytes == null ? 0 : audioBytes);
            choices.add(new DownloadChoice(
                    height == null ? "Video" : equivalentLines(bestVideo) + "p",
                    Kind.VIDEO, FALLBACK_VIDEO_SELECTOR, null, Collections.emptyMap(), estimatedBytes));
        }
        choices.add(audioChoice(audioBytes));
        return choices;
    }

    private static int compareVideo(FormatInput left, FormatInput right) {
        int leftHeight = left.getHeight() == null ? 0 : left.getHeight();
        int rightHeight = right.getHeight() == null ? 0 : right.getHeight();
        int heightOrder = Integer.compare(leftHeight, rightHeight);
        return heightOrder != 0 ? heightOrder : Boolean.compare(hasAudio(left), hasAudio(right));
    }

    private static DownloadChoice audioChoice(Long approxBytes) {
        return new DownloadChoice("Audio (mp3)", Kind.AUDIO, "bestaudio/best", null, Collections.emptyMap(), approxBytes);
    }

    /** yt-dlp writes "none" when there is no video, and leaves the codec out when it does not know. */
    private static boolean hasVideo(FormatInput format) {
        if (format.getVcodec() != null) return !"none".equals(format.getVcodec());
        return format.getHeight() != null || VIDEO_EXTENSIONS.contains(format.getExt());
    }

    private static boolean hasAudio(FormatInput format) {
        return !"none".equals(format.getAcodec());
    }
}
