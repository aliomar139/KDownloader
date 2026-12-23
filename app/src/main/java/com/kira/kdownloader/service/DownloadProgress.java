package com.kira.kdownloader.service;

/**
 * One percentage for a whole download that never moves backwards.
 *
 * <p>Higher qualities arrive as two files, picture first and sound second, and yt-dlp counts from 0
 * to 100 for each. The picture is by far the larger one, so it gets most of the range.
 */
final class DownloadProgress {
    private static final int FIRST_PART_SHARE = 90;
    /** A fall this large means that the next file started, not that the estimate was corrected. */
    private static final float NEXT_PART_DROP = 30f;

    private final boolean twoParts;
    private boolean secondPart;
    private float last;
    private int shown;

    DownloadProgress(boolean twoParts) {
        this.twoParts = twoParts;
    }

    int update(float percent) {
        float value = Math.max(0f, Math.min(100f, percent));
        if (twoParts && last - value > NEXT_PART_DROP) secondPart = true;
        last = value;
        float total = value;
        if (twoParts) {
            total = secondPart
                    ? FIRST_PART_SHARE + value * (100 - FIRST_PART_SHARE) / 100f
                    : value * FIRST_PART_SHARE / 100f;
        }
        shown = Math.max(shown, (int) total);
        return shown;
    }
}
