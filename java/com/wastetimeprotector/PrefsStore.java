package com.wastetimeprotector;

import android.content.Context;
import android.content.SharedPreferences;

/** Store over SharedPreferences (file "wtp"). */
public final class PrefsStore implements Store {
    private final SharedPreferences p;

    public PrefsStore(Context ctx) {
        p = ctx.getSharedPreferences("wtp", Context.MODE_PRIVATE);
    }

    public int getInt(String key, int def) { return p.getInt(key, def); }
    public void putInt(String key, int value) { p.edit().putInt(key, value).apply(); }
    public String getString(String key, String def) { return p.getString(key, def); }
    public void putString(String key, String value) { p.edit().putString(key, value).apply(); }
    public void remove(String key) { p.edit().remove(key).apply(); }
}
