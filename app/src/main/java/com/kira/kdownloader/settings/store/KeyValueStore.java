package com.kira.kdownloader.settings.store;

import androidx.lifecycle.LiveData;

import java.util.Set;

public interface KeyValueStore {
    String getString(String key, String defaultValue);
    int getInt(String key, int defaultValue);
    boolean getBoolean(String key, boolean defaultValue);
    boolean contains(String key);
    Set<String> keys();
    LiveData<String> getChanges();
    void edit(EditorAction action);

    interface EditorAction { void apply(Editor editor); }

    interface Editor {
        Editor putString(String key, String value);
        Editor putInt(String key, int value);
        Editor putBoolean(String key, boolean value);
        Editor remove(String key);
        Editor clear();
    }
}
