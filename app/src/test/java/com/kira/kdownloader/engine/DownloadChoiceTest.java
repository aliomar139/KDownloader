package com.kira.kdownloader.engine;

import com.kira.kdownloader.settings.AudioFormat;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

public class DownloadChoiceTest {
    private static DownloadChoice choice(String label, FormatSelector.Kind kind) {
        return new DownloadChoice(label, kind, "selector", null, null, null);
    }

    private static final DownloadChoice AUDIO = choice("Audio (mp3)", FormatSelector.Kind.AUDIO);
    private static final List<DownloadChoice> CHOICES = Arrays.asList(
            choice("1080p", FormatSelector.Kind.VIDEO), choice("720p", FormatSelector.Kind.VIDEO),
            choice("480p", FormatSelector.Kind.VIDEO), AUDIO);

    @Test public void audioFormatChangesTheLabelAndSurvivesRetries() {
        DownloadChoice opus = AUDIO.withAudioFormat(AudioFormat.OPUS);
        assertEquals("Audio (opus)", opus.getLabel());
        assertEquals(AudioFormat.OPUS, opus.withFormatSelector("best").getAudioFormat());
        assertEquals(AudioFormat.OPUS, opus.withDirect("https://example.com/a", null).getAudioFormat());
    }

    @Test public void audioFormatDoesNotTouchVideos() {
        DownloadChoice video = CHOICES.get(0);
        assertSame(video, video.withAudioFormat(AudioFormat.OPUS));
        assertNull(video.getAudioFormat());
    }

    @Test public void preferredVideoIsTheBestWithinTheLimit() {
        assertEquals("1080p", FormatSelector.preferredVideo(CHOICES, Integer.MAX_VALUE).getLabel());
        assertEquals("720p", FormatSelector.preferredVideo(CHOICES, 720).getLabel());
    }

    @Test public void preferredVideoIsTheSmallestWhenAllAreAboveTheLimit() {
        assertEquals("480p", FormatSelector.preferredVideo(CHOICES, 360).getLabel());
    }

    @Test public void preferredVideoIsMissingForAudioOnlyLinks() {
        assertNull(FormatSelector.preferredVideo(Collections.singletonList(AUDIO), 1080));
    }

    @Test public void preferredVideoAcceptsAnUnknownSize() {
        DownloadChoice unknown = choice("Video", FormatSelector.Kind.VIDEO);
        assertSame(unknown, FormatSelector.preferredVideo(Arrays.asList(unknown, AUDIO), 720));
    }
}
