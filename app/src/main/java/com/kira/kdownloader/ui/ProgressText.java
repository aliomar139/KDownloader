package com.kira.kdownloader.ui;

import com.kira.kdownloader.service.DownloadEvents;
import com.kira.kdownloader.util.FormattingKt;

/** Words for the state of a download, the same on every screen. */
final class ProgressText {
    private ProgressText() {}

    /** True while there is no percentage worth showing. */
    static boolean isIndeterminate(DownloadEvents.State state) {
        return state.getPhase() != DownloadEvents.Phase.RUNNING
                || state.getPercent() < 0 || state.getPercent() >= 100;
    }

    static String of(DownloadEvents.State state) {
        if (state.getPhase() == DownloadEvents.Phase.QUEUED) return "Waiting for its turn";
        if (state.getPhase() != DownloadEvents.Phase.RUNNING || state.getPercent() < 0) return "Preparing\u2026";
        if (state.getPercent() >= 100) return "Finishing\u2026";
        String remaining = FormattingKt.formatEta(state.getEtaSeconds());
        return remaining.isEmpty() ? "Downloading\u2026" : remaining + " left";
    }
}
