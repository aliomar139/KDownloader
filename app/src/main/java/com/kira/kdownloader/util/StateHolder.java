package com.kira.kdownloader.util;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

public final class StateHolder<T> {
    private final MutableLiveData<T> live;
    private volatile T value;

    public StateHolder(@NonNull T initial) {
        value = initial;
        live = new MutableLiveData<>(initial);
    }

    @NonNull
    public T get() {
        return value;
    }

    /**
     * Always posts, even on the main thread. Setting directly there would let an older value that a
     * worker posted earlier arrive afterwards and replace the newer one.
     */
    public synchronized void set(@NonNull T next) {
        value = next;
        live.postValue(next);
    }

    public synchronized void update(@NonNull Transform<T> transform) {
        set(transform.apply(value));
    }

    @NonNull
    public LiveData<T> live() {
        return live;
    }

    public interface Transform<T> {
        @NonNull
        T apply(@NonNull T current);
    }
}
