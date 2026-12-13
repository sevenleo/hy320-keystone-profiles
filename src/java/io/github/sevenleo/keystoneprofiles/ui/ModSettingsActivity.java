package io.github.sevenleo.keystoneprofiles.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.sevenleo.keystoneprofiles.Prefs;
import io.github.sevenleo.keystoneprofiles.ThemeKit;
import io.github.sevenleo.keystoneprofiles.profile.ProfileApply;

/**
 * Entry point of Keystone Profiles. Programmatic UI (no layout XML resources).
 * Strings are resolved by name via getIdentifier because there is no generated R class
 * for the io.github.sevenleo.keystoneprofiles package in the dex.
 * Calls ThemeKit.apply FIRST in onCreate, before setContentView.
 */
public class ModSettingsActivity extends Activity {
    private TextView statusLine;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeKit.apply(this);
        super.onCreate(savedInstanceState);

        boolean dark = "dark".equals(Prefs.getThemeMode(this));
        int textColor = dark ? Color.parseColor("#EEEEEE") : Color.parseColor("#222222");
        int bgColor = dark ? Color.parseColor("#FF121212") : Color.parseColor("#FFFFFFFF");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        root.setBackgroundColor(bgColor);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);

        addText(root, rs("mod_settings_title"), 22f, textColor, Gravity.CENTER_HORIZONTAL, 0, 0);
        TextView note = addText(root, rs("mod_settings_note"), 14f,
                dark ? Color.parseColor("#BBBBBB") : Color.parseColor("#666666"),
                Gravity.CENTER_HORIZONTAL, 16, 24);

        Button btnProjector = button(rs("mod_btn_projector_settings"), textColor, bgColor);
        btnProjector.setOnClickListener(v -> openProjectorSettings());
        root.addView(btnProjector);

        Button btnProfiles = button(rs("mod_btn_profiles"), textColor, bgColor);
        btnProfiles.setOnClickListener(v -> {
            Intent i = new Intent(ModSettingsActivity.this, ProfileListActivity.class);
            startActivity(i);
        });
        root.addView(btnProfiles);

        // Theme toggle (last item, D-pad friendly: always flips light <-> dark visibly)
        Button btnTheme = button("Theme: " + themeLabel(Prefs.getThemeMode(this)), textColor, bgColor);
        btnTheme.setOnClickListener(v -> {
            boolean nowDark = renderedDark(ModSettingsActivity.this);
            ThemeKit.setMode(ModSettingsActivity.this, nowDark ? "light" : "dark");
        });
        root.addView(btnTheme);

        statusLine = addText(root, "", 12f,
                dark ? Color.parseColor("#BBBBBB") : Color.parseColor("#666666"),
                Gravity.LEFT, 24, 0);
        refreshStatus();

        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(scroll);
    }

    private String themeLabel(String mode) {
        if ("light".equals(mode)) {
            return rs("mod_theme_light");
        }
        if ("dark".equals(mode)) {
            return rs("mod_theme_dark");
        }
        return rs(renderedDark(this) ? "mod_theme_dark" : "mod_theme_light"); // system
    }

    /** The theme actually being rendered right now, resolving the "system" mode. */
    private static boolean renderedDark(Activity a) {
        if ("light".equals(Prefs.getThemeMode(a))) {
            return false;
        }
        if ("dark".equals(Prefs.getThemeMode(a))) {
            return true;
        }
        int uiMode = a.getResources().getConfiguration().uiMode;
        return (uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    private void refreshStatus() {
        boolean dark = "dark".equals(Prefs.getThemeMode(this));
        int textColor = dark ? Color.parseColor("#BBBBBB") : Color.parseColor("#666666");
        statusLine.setTextColor(textColor);
        statusLine.setText(rs(originalInstalled() ? "mod_status_original_found" : "mod_toast_original_missing")
                + "  |  mode: " + Prefs.getThemeMode(this));
    }

    private Button button(String label, int textColor, int bgColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(textColor);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 10;
        b.setLayoutParams(lp);
        return b;
    }

    private TextView addText(LinearLayout parent, String text, float size, int color, int gravity, int top, int bottom) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(size);
        tv.setTextColor(color);
        tv.setGravity(gravity);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = top;
        lp.bottomMargin = bottom;
        tv.setLayoutParams(lp);
        parent.addView(tv);
        return tv;
    }

    /** Resolve a string resource by name (no R class available). Falls back to the raw name. */
    private String rs(String name) {
        int id = getResources().getIdentifier(name, "string", getPackageName());
        if (id != 0) {
            return getString(id);
        }
        return name;
    }

    /** Opens the original app's settings screen; corrections run there, as uid 1000. */
    private void openProjectorSettings() {
        try {
            Intent i = new Intent();
            i.setClassName(ProfileApply.ORIGINAL_PACKAGE,
                    "com.softwinner.tcorrection.projection.ProjectionSettingActivity");
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, rs("mod_toast_original_missing"), Toast.LENGTH_LONG).show();
        }
    }

    private boolean originalInstalled() {
        try {
            getPackageManager().getPackageInfo(ProfileApply.ORIGINAL_PACKAGE, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }
}
