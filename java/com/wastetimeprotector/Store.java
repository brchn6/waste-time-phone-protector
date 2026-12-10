package com.wastetimeprotector;

/** Tiny key-value store: SharedPreferences on the phone, a map in tests. */
public interface Store {
    int getInt(String key, int def);
    void putInt(String key, int value);
    String getString(String key, String def);
    void putString(String key, String value);
    void remove(String key);
}
