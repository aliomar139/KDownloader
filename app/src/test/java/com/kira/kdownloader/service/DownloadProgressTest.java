package com.kira.kdownloader.service;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DownloadProgressTest {
    @Test public void oneFileIsShownAsReported() {
        DownloadProgress progress = new DownloadProgress(false);
        assertEquals(0, progress.update(-1f));
        assertEquals(42, progress.update(42.7f));
        assertEquals(100, progress.update(100f));
    }

    @Test public void soundContinuesWhereThePictureEnded() {
        DownloadProgress progress = new DownloadProgress(true);
        assertEquals(45, progress.update(50f));
        assertEquals(90, progress.update(100f));
        assertEquals(90, progress.update(0f));
        assertEquals(95, progress.update(50f));
        assertEquals(100, progress.update(100f));
    }

    @Test public void aCorrectedEstimateDoesNotMoveItBackwards() {
        DownloadProgress progress = new DownloadProgress(true);
        assertEquals(36, progress.update(40f));
        assertEquals(36, progress.update(35f));
        assertEquals(45, progress.update(50f));
    }
}
