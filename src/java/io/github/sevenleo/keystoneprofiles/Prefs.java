package io.github.sevenleo.keystoneprofiles;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Tiny preference store for the mod's own settings (theme mode).
 */
public final class Prefs {
    private static final String NAME = "keystoneprofiles";
    private static final String KEY_THEME = "mod_theme";
    private static final String DEFAULT_THEME = "dark"; // system | light | dark

    private Prefs() { }

    public static String getThemeMode(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        return sp.getString(KEY_THEME, DEFAULT_THEME);
    }

    public static void setThemeMode(Context ctx, String mode) {
        if (mode == null) {
            mode = DEFAULT_THEME;
        }
        SharedPreferences sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        sp.edit().putString(KEY_THEME, mode).apply();
    }
}
