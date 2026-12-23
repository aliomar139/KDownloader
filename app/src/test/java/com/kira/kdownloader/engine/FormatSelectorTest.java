package com.kira.kdownloader.engine;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class FormatSelectorTest {
    private FormatInput video(String id, int height) {
        return new FormatInput(id, "mp4", height, "avc1", "mp4a");
    }

    private FormatInput input(String id, int height, String audio, String url, Map<String, String> headers) {
        return new FormatInput(id, "mp4", null, height, "avc1", audio, url, headers, null);
    }

    private List<String> labels(List<DownloadChoice> choices) {
        List<String> result = new ArrayList<>();
        for (DownloadChoice choice : choices) result.add(choice.getLabel());
        return result;
    }

    @Test public void returnsVideoChoicesHighToLowPlusOneAudioChoice() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(video("a", 360), video("b", 1080), video("c", 720)));
        assertEquals(Arrays.asList("1080p", "720p", "360p", "Audio (mp3)"), labels(choices));
        assertEquals(FormatSelector.Kind.AUDIO, choices.get(choices.size() - 1).getKind());
    }

    @Test public void dedupesRepeatedHeights() {
        assertEquals(Arrays.asList("720p", "Audio (mp3)"), labels(FormatSelector.choices(Arrays.asList(video("a", 720), video("b", 720)))));
    }

    @Test public void audioOnlySourceYieldsJustTheAudioChoice() {
        List<DownloadChoice> choices = FormatSelector.choices(Collections.singletonList(new FormatInput("a", "m4a", null, "none", "mp4a")));
        assertEquals(1, choices.size());
        assertEquals("Audio (mp3)", choices.get(0).getLabel());
        assertEquals(FormatSelector.Kind.AUDIO, choices.get(0).getKind());
    }

    @Test public void videoChoiceUsesHeightCappedSelector() {
        assertEquals("bestvideo[height<=720]+bestaudio/best[height<=720]", FormatSelector.choices(Collections.singletonList(video("a", 720))).get(0).getFormatSelector());
    }

    private FormatInput sized(String id, int width, int height) {
        return new FormatInput(id, "mp4", width, height, "avc1", "none", null, null, null);
    }

    @Test public void leavesOutQualitiesAbove1080pWhenThereIsAChoice() {
        assertEquals(Arrays.asList("1080p", "Audio (mp3)"),
                labels(FormatSelector.choices(Arrays.asList(video("a", 1440), video("b", 1080), video("c", 240)))));
    }

    @Test public void widescreenFilmsAreNamedByTheFrameTheyFill() {
        // The real sizes YouTube serves for Sintel.
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(
                sized("a", 256, 128), sized("b", 426, 182), sized("c", 640, 272), sized("d", 854, 364),
                sized("e", 1280, 546), sized("f", 1920, 818), sized("g", 2048, 872)));
        assertEquals(Arrays.asList("1080p", "720p", "480p", "360p", "Audio (mp3)"), labels(choices));
        assertEquals("bestvideo[height<=872]+bestaudio/best[height<=872]", choices.get(0).getFormatSelector());
        assertEquals("bestvideo[height<=546]+bestaudio/best[height<=546]", choices.get(1).getFormatSelector());
    }

    @Test public void verticalVideosAreNamedByTheirShortSide() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(sized("a", 1080, 1920), sized("b", 720, 1280)));
        assertEquals(Arrays.asList("1080p", "720p", "Audio (mp3)"), labels(choices));
        assertEquals("bestvideo[height<=1280]+bestaudio/best[height<=1280]", choices.get(1).getFormatSelector());
    }

    @Test public void aVideoOfUnusualOrUnknownSizeIsStillOffered() {
        assertEquals(Arrays.asList("240p", "Audio (mp3)"), labels(FormatSelector.choices(Collections.singletonList(video("a", 240)))));
        List<DownloadChoice> unknown = FormatSelector.choices(Collections.singletonList(new FormatInput("a", "mp4", null, "h264", "aac")));
        assertEquals(Arrays.asList("Video", "Audio (mp3)"), labels(unknown));
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, unknown.get(0).getFormatSelector());
    }

    @Test public void instagramExposesOneBestVideoQualityPlusAudio() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(video("low", 640), video("best", 960)), "https://www.instagram.com/reel/example/");
        assertEquals(Arrays.asList("960p", "Audio (mp3)"), labels(choices));
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, choices.get(0).getFormatSelector());
    }

    @Test public void tiktokLetsTheExtractorChooseACompleteVideo() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(
                video("combined", 720), input("video-only", 1080, "none", null, Collections.emptyMap())), "https://vt.tiktok.com/example/");
        assertEquals(Arrays.asList("1080p", "Audio (mp3)"), labels(choices));
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, choices.get(0).getFormatSelector());
    }

    @Test public void tiktokDoesNotReuseExpiringDirectUrlsWithoutExtractorCookies() {
        Map<String, String> headers = new HashMap<>();
        headers.put("Referer", "https://www.tiktok.com/");
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(
                input("combined", 720, "mp4a", "https://video.example/tiktok.mp4", headers),
                input("video-only", 1080, "none", "https://video.example/tiktok-video-only.mp4", Collections.emptyMap())),
                "https://www.tiktok.com/@example/video/1");
        DownloadChoice video = choices.get(0);
        assertEquals("1080p", video.getLabel());
        assertEquals(null, video.getDirectUrl());
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, video.getFormatSelector());
    }

    @Test public void facebookReelExposesOneBestVideoQualityPlusAudio() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(video("low", 540), video("best", 1350)), "https://www.facebook.com/reel/123456789/");
        assertEquals(Arrays.asList("1350p", "Audio (mp3)"), labels(choices));
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, choices.get(0).getFormatSelector());
    }

    @Test public void facebookPostMergesAudioWhenItsBestVideoIsVideoOnly() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(
                video("combined", 640), input("video-only", 1280, "none", null, Collections.emptyMap())),
                "https://m.facebook.com/example/posts/123456789/");
        assertEquals(Arrays.asList("1280p", "Audio (mp3)"), labels(choices));
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, choices.get(0).getFormatSelector());
    }

    @Test public void fbWatchLinksUseTheFacebookSingleQualityBehavior() {
        List<DownloadChoice> choices = FormatSelector.choices(Collections.singletonList(video("watch-best", 960)), "https://fb.watch/example/");
        assertEquals(FormatSelector.FALLBACK_VIDEO_SELECTOR, choices.get(0).getFormatSelector());
        assertEquals(FormatSelector.Kind.VIDEO, choices.get(0).getKind());
    }

    @Test public void singleQualityDetectionDoesNotTrustLookalikeDomains() {
        assertEquals(false, FormatSelector.usesSingleVideoQuality("https://instagram.com.example.test/reel/1"));
        assertEquals(false, FormatSelector.usesSingleVideoQuality("https://facebook.com.example.test/reel/1"));
    }

    @Test public void videosWithoutCodecNamesAreStillVideos() {
        // What yt-dlp returns for archive.org/details/Sintel: sizes, but no codecs.
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(
                withoutCodecs("0", "mp4", 564, 240, 77410288L),
                withoutCodecs("1", "ogv", 704, 304, 69900656L),
                withoutCodecs("2", "mp4", 2048, 872, 282690045L)));
        // The ogv is left out because Android cannot play it.
        assertEquals(Arrays.asList("1080p", "Audio (mp3)"), labels(choices));
        assertEquals(Long.valueOf(282690045L), choices.get(0).getApproxBytes());
    }

    @Test public void audioFilesWithoutCodecNamesAreNotVideos() {
        List<DownloadChoice> choices = FormatSelector.choices(Arrays.asList(
                withoutCodecs("0", "mp3", null, null, 5000L), withoutCodecs("1", "flac", null, null, 9000L)));
        assertEquals(Arrays.asList("Audio (mp3)"), labels(choices));
    }

    private static FormatInput withoutCodecs(String id, String ext, Integer width, Integer height, Long size) {
        return new FormatInput(id, ext, width, height, null, null, null, null, size);
    }
}
