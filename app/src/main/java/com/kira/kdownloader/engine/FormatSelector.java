package com.kira.kdownloader.engine;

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
    private static final List<Integer> PREFERRED_HEIGHTS = Arrays.asList(1080, 720, 480, 360);
    private static final Set<String> SINGLE_QUALITY_HOSTS = new HashSet<>(Arrays.asList(
            "instagram.com", "instagr.am", "tiktok.com", "tiktokv.com", "douyin.com", "facebook.com", "fb.com", "fb.watch"));

    public enum Kind { VIDEO, AUDIO }

    private FormatSelector() {}

    public static List<DownloadChoice> choices(List<FormatInput> formats) { return choices(formats, ""); }

    public static List<DownloadChoice> choices(List<FormatInput> formats, String sourceUrl) {
        if (usesSingleVideoQuality(sourceUrl)) {
            return singleQualityChoices(formats);
        }
        Set<Integer> heights = new HashSet<>();
        for (FormatInput format : formats) if (hasVideo(format) && format.getHeight() != null) heights.add(format.getHeight());
        Long audioBytes = bestAudioBytes(formats);
        List<DownloadChoice> result = new ArrayList<>();
        for (Integer height : PREFERRED_HEIGHTS) {
            if (!heights.contains(height)) continue;
            result.add(new DownloadChoice(
                    height + "p", Kind.VIDEO,
                    "bestvideo[height<=" + height + "]+bestaudio/best[height<=" + height + "]",
                    null, Collections.emptyMap(), videoBytes(formats, height, audioBytes)));
        }
        result.add(audioChoice(audioBytes));
        return result;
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
                    height == null ? "Video" : height + "p",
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

    private static boolean hasVideo(FormatInput format) {
        return format.getVcodec() != null && !"none".equals(format.getVcodec());
    }

    private static boolean hasAudio(FormatInput format) {
        return format.getAcodec() != null && !"none".equals(format.getAcodec());
    }
}
