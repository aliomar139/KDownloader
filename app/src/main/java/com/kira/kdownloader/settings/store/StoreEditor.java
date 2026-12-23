package com.kira.kdownloader.settings.store;

/** Turns every edit into one operation on text; a null value removes the key, a null key clears all. */
final class StoreEditor implements KeyValueStore.Editor {
    interface Operation { void apply(String key, String value); }

    private final Operation operation;

    StoreEditor(Operation operation) { this.operation = operation; }

    @Override public KeyValueStore.Editor putString(String key, String value) {
        operation.apply(key, value);
        return this;
    }

    @Override public KeyValueStore.Editor putInt(String key, int value) {
        operation.apply(key, Integer.toString(value));
        return this;
    }

    @Override public KeyValueStore.Editor putBoolean(String key, boolean value) {
        operation.apply(key, Boolean.toString(value));
        return this;
    }

    @Override public KeyValueStore.Editor remove(String key) {
        operation.apply(key, null);
        return this;
    }

    @Override public KeyValueStore.Editor clear() {
        operation.apply(null, null);
        return this;
    }
}
