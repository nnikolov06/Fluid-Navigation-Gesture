package io.github.fnglocal;

import android.content.SharedPreferences;
import android.content.res.Configuration;

enum GestureZone {
    LEFT(R.string.zone_left, new Size(6, 48, 14), new Size(40, 700, 280)),
    RIGHT(R.string.zone_right, new Size(6, 48, 14), new Size(40, 700, 280)),
    BOTTOM(R.string.zone_bottom, new Size(40, 360, 120), new Size(6, 48, 20));

    private static final String KEY_PREFIX = "zone_";

    final int label;
    final Size width;
    final Size height;

    private final String enabledKey;
    private final String widthKey;
    private final String heightKey;

    GestureZone(int label, Size width, Size height) {
        this.label = label;
        this.width = width;
        this.height = height;
        String prefix = KEY_PREFIX + name().toLowerCase(java.util.Locale.ROOT);
        enabledKey = prefix + "_enabled";
        widthKey = prefix + "_width";
        heightKey = prefix + "_height";
    }

    boolean isEnabled(SharedPreferences preferences) {
        return preferences.getBoolean(enabledKey, true);
    }

    void setEnabled(SharedPreferences preferences, boolean enabled) {
        preferences.edit().putBoolean(enabledKey, enabled).apply();
    }

    int widthDp(SharedPreferences preferences) {
        return width.clamp(preferences.getInt(widthKey, width.defaultDp));
    }

    int heightDp(SharedPreferences preferences, Configuration config) {
        int defaultDp = this == BOTTOM ? height.defaultDp
                : Math.min(height.defaultDp, config.screenHeightDp / 2);
        return height.clamp(preferences.getInt(heightKey, defaultDp));
    }

    void setWidthDp(SharedPreferences preferences, int dp) {
        preferences.edit().putInt(widthKey, width.clamp(dp)).apply();
    }

    void setHeightDp(SharedPreferences preferences, int dp) {
        preferences.edit().putInt(heightKey, height.clamp(dp)).apply();
    }

    static boolean ownsPreference(String key) {
        return key != null && key.startsWith(KEY_PREFIX);
    }

    record Size(int minDp, int maxDp, int defaultDp) {
        int clamp(int dp) {
            return Math.clamp(dp, minDp, maxDp);
        }
    }
}
