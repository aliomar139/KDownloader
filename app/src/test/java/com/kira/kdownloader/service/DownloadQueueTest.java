package com.kira.kdownloader.service;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class DownloadQueueTest {
    private final DownloadQueue<String> queue = new DownloadQueue<>();

    private void addThree() {
        for (String id : new String[]{"a", "b", "c"}) queue.add(id, id.toUpperCase());
    }

    @Test public void startsInOrderUpToTheLimit() {
        addThree();
        assertEquals(Arrays.asList("A", "B"), queue.startNext(2));
        assertEquals(Collections.emptyList(), queue.startNext(2));
        queue.finish("a");
        assertEquals(Collections.singletonList("C"), queue.startNext(2));
    }

    @Test public void staysBusyUntilTheLastDownloadEnds() {
        addThree();
        queue.startNext(3);
        queue.finish("a");
        queue.finish("b");
        assertFalse(queue.isEmpty());
        queue.finish("c");
        assertTrue(queue.isEmpty());
    }

    @Test public void aWaitingDownloadCanBeTakenOut() {
        addThree();
        queue.startNext(1);
        assertEquals("B", queue.removeWaiting("b"));
        assertNull("already running", queue.removeWaiting("a"));
        queue.finish("a");
        assertEquals(Collections.singletonList("C"), queue.startNext(1));
    }

    @Test public void aLoweredLimitLetsRunningDownloadsFinish() {
        addThree();
        queue.startNext(2);
        queue.finish("a");
        assertEquals(Collections.emptyList(), queue.startNext(1));
        assertEquals(2, queue.size());
    }

    @Test public void alwaysAllowsAtLeastOneDownload() {
        addThree();
        assertEquals(Collections.singletonList("A"), queue.startNext(0));
    }
}
