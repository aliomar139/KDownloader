package com.kira.kdownloader.service;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Decides which downloads run and which wait, first come first served. Not thread safe: the
 * service uses it from the main thread only.
 */
final class DownloadQueue<T> {
    private final Map<String, T> waiting = new LinkedHashMap<>();
    private final Map<String, T> running = new LinkedHashMap<>();

    void add(String id, T job) {
        if (!running.containsKey(id)) waiting.put(id, job);
    }

    /** Moves as many waiting downloads to running as the limit leaves room for. */
    List<T> startNext(int limit) {
        List<T> started = new ArrayList<>();
        while (running.size() < Math.max(1, limit) && !waiting.isEmpty()) {
            String id = waiting.keySet().iterator().next();
            T job = waiting.remove(id);
            running.put(id, job);
            started.add(job);
        }
        return started;
    }

    /** Takes out a download that has not started, or returns null when it is not waiting. */
    @Nullable T removeWaiting(String id) { return waiting.remove(id); }

    @Nullable T getRunning(String id) { return running.get(id); }

    void finish(String id) { running.remove(id); }

    Collection<T> running() { return new ArrayList<>(running.values()); }

    Collection<T> waiting() { return new ArrayList<>(waiting.values()); }

    int size() { return waiting.size() + running.size(); }

    boolean isEmpty() { return size() == 0; }
}
