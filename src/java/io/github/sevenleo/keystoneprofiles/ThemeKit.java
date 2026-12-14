package io.github.sevenleo.keystoneprofiles;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.util.Log;

/**
 * Applies the persisted theme mode to an activity before its content view is set.
 * Only the dark override is applied programmatically; light/system fall back to the
 * manifest-declared theme so screens that use Theme.Settings2 keep their look.
 */
public final class ThemeKit {
    private static final String TAG = "KeystoneProfiles";
    private static final String DARK_STYLE = "Theme.Settings.Dark";
    private static final String DARK_STYLE2 = "Theme.Settings2.Dark";

    private ThemeKit() { }

    public static String mode(Context ctx) {
        return Prefs.getThemeMode(ctx);
    }

    public static void setMode(Context ctx, String mode) {
        Prefs.setThemeMode(ctx, mode);
        if (ctx instanceof Activity) {
            ((Activity) ctx).recreate();
        }
    }

    /** Returns true when dark theme is active, resolving "system" against uiMode. */
    public static boolean isDark(Context ctx) {
        String m = Prefs.getThemeMode(ctx);
        if ("dark".equals(m)) {
            return true;
        }
        if ("light".equals(m)) {
            return false;
        }
        int uiMode = ctx.getResources().getConfiguration().uiMode;
        return (uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    public static void apply(Activity activity) {
        if (isDark(activity)) {
            int id = activity.getResources().getIdentifier(DARK_STYLE, "style", activity.getPackageName());
            if (id == 0) {
                id = activity.getResources().getIdentifier(DARK_STYLE2, "style", activity.getPackageName());
            }
            if (id != 0) {
                activity.setTheme(id);
                Log.d(TAG, "dark theme applied id=" + id);
            } else {
                Log.w(TAG, "dark style not found; keeping manifest theme");
            }
        }
        // light / system-light: do nothing, manifest theme applies
    }
}
