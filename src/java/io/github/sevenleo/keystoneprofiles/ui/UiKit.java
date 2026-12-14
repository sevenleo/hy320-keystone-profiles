package io.github.sevenleo.keystoneprofiles.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.StateSet;
import android.view.Gravity;
import android.widget.Button;
import android.widget.TextView;

/**
 * Programmatic UI palette, D-pad focus drawables, and styled controls for Keystone Profiles.
 * Built strictly on Android API 30 framework primitives (no AndroidX or generated R class).
 */
final class UiKit {
    private UiKit() { }

    static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    static final class Palette {
        final int bg;
        final int surface;
        final int surfaceFocused;
        final int surfaceSecondary;
        final int surfaceSecondaryFocused;
        final int border;
        final int divider;
        final int textPrimary;
        final int textSecondary;
        final int textMuted;
        final int accent;
        final int accentFocused;
        final int onAccent;
        final int focusStroke;
        final int projectedAccent;
        final int projectedBg;
        final int projectedText;
        final int projectedCardBorder;
        final int dangerBg;
        final int dangerBorder;
        final int dangerText;
        final int dangerFocusedBg;
        final int dangerFocusedText;
        final int warningBg;
        final int warningText;
        final int keyBg;
        final int keyUtilBg;
        final int keyFocusedBg;

        private Palette(
                int bg, int surface, int surfaceFocused,
                int surfaceSecondary, int surfaceSecondaryFocused,
                int border, int divider,
                int textPrimary, int textSecondary, int textMuted,
                int accent, int accentFocused, int onAccent, int focusStroke,
                int projectedAccent, int projectedBg, int projectedText, int projectedCardBorder,
                int dangerBg, int dangerBorder, int dangerText,
                int dangerFocusedBg, int dangerFocusedText,
                int warningBg, int warningText,
                int keyBg, int keyUtilBg, int keyFocusedBg) {
            this.bg = bg;
            this.surface = surface;
            this.surfaceFocused = surfaceFocused;
            this.surfaceSecondary = surfaceSecondary;
            this.surfaceSecondaryFocused = surfaceSecondaryFocused;
            this.border = border;
            this.divider = divider;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.textMuted = textMuted;
            this.accent = accent;
            this.accentFocused = accentFocused;
            this.onAccent = onAccent;
            this.focusStroke = focusStroke;
            this.projectedAccent = projectedAccent;
            this.projectedBg = projectedBg;
            this.projectedText = projectedText;
            this.projectedCardBorder = projectedCardBorder;
            this.dangerBg = dangerBg;
            this.dangerBorder = dangerBorder;
            this.dangerText = dangerText;
            this.dangerFocusedBg = dangerFocusedBg;
            this.dangerFocusedText = dangerFocusedText;
            this.warningBg = warningBg;
            this.warningText = warningText;
            this.keyBg = keyBg;
            this.keyUtilBg = keyUtilBg;
            this.keyFocusedBg = keyFocusedBg;
        }

        static Palette of(boolean dark) {
            if (dark) {
                return new Palette(
                        Color.parseColor("#111317"),
                        Color.parseColor("#1B1E24"),
                        Color.parseColor("#252A33"),
                        Color.parseColor("#22262E"),
                        Color.parseColor("#2E3440"),
                        Color.parseColor("#2D333D"),
                        Color.parseColor("#252A33"),
                        Color.parseColor("#F2F4F7"),
                        Color.parseColor("#9AA3B0"),
                        Color.parseColor("#6E7785"),
                        Color.parseColor("#E5854D"),
                        Color.parseColor("#F09A65"),
                        Color.parseColor("#111317"),
                        Color.parseColor("#6AB8F7"),
                        Color.parseColor("#34D399"),
                        Color.parseColor("#132A1E"),
                        Color.parseColor("#4ADE80"),
                        Color.parseColor("#265C41"),
                        Color.parseColor("#2A1A1C"),
                        Color.parseColor("#5C2B30"),
                        Color.parseColor("#F87171"),
                        Color.parseColor("#C93B3B"),
                        Color.parseColor("#FFFFFF"),
                        Color.parseColor("#2E1E14"),
                        Color.parseColor("#FBBF24"),
                        Color.parseColor("#232830"),
                        Color.parseColor("#2D3340"),
                        Color.parseColor("#384152")
                );
            }
            return new Palette(
                    Color.parseColor("#F4F6F9"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#EDF3FA"),
                    Color.parseColor("#E9EEF4"),
                    Color.parseColor("#DCE6F2"),
                    Color.parseColor("#D8DFE8"),
                    Color.parseColor("#E2E8F0"),
                    Color.parseColor("#161B22"),
                    Color.parseColor("#57606A"),
                    Color.parseColor("#7B8490"),
                    Color.parseColor("#C45D24"),
                    Color.parseColor("#AE4F1B"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#2563EB"),
                    Color.parseColor("#16A34A"),
                    Color.parseColor("#DCFCE7"),
                    Color.parseColor("#166534"),
                    Color.parseColor("#86EFAC"),
                    Color.parseColor("#FEE2E2"),
                    Color.parseColor("#FCA5A5"),
                    Color.parseColor("#B91C1C"),
                    Color.parseColor("#DC2626"),
                    Color.parseColor("#FFFFFF"),
                    Color.parseColor("#FEF3C7"),
                    Color.parseColor("#92400E"),
                    Color.parseColor("#E9EEF4"),
                    Color.parseColor("#DDE4EE"),
                    Color.parseColor("#CDE0F7")
            );
        }
    }

    private static GradientDrawable rounded(int fill, int strokeWidth, int strokeColor, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (strokeWidth > 0) {
            d.setStroke(strokeWidth, strokeColor);
        }
        return d;
    }

    private static Drawable focusStateDrawable(Drawable normal, Drawable focused, Drawable pressed) {
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(StateSet.WILD_CARD, normal);
        return sld;
    }

    static Drawable cardBg(Context ctx, Palette p, boolean projected) {
        int r = dp(ctx, 12);
        int normalBorder = projected ? p.projectedCardBorder : p.border;
        Drawable normal = rounded(p.surface, dp(ctx, 1), normalBorder, r);
        Drawable focused = rounded(p.surfaceFocused, dp(ctx, 3), p.focusStroke, r);
        return focusStateDrawable(normal, focused, focused);
    }

    static Drawable primaryBtnBg(Context ctx, Palette p) {
        int r = dp(ctx, 10);
        Drawable normal = rounded(p.accent, 0, 0, r);
        Drawable focused = rounded(p.accentFocused, dp(ctx, 3), p.focusStroke, r);
        return focusStateDrawable(normal, focused, focused);
    }

    static Drawable secondaryBtnBg(Context ctx, Palette p) {
        int r = dp(ctx, 10);
        Drawable normal = rounded(p.surfaceSecondary, dp(ctx, 1), p.border, r);
        Drawable focused = rounded(p.surfaceSecondaryFocused, dp(ctx, 3), p.focusStroke, r);
        return focusStateDrawable(normal, focused, focused);
    }

    static Drawable dangerBtnBg(Context ctx, Palette p) {
        int r = dp(ctx, 10);
        Drawable normal = rounded(p.dangerBg, dp(ctx, 1), p.dangerBorder, r);
        Drawable focused = rounded(p.dangerFocusedBg, dp(ctx, 3), p.focusStroke, r);
        return focusStateDrawable(normal, focused, focused);
    }

    static Drawable keyBtnBg(Context ctx, Palette p, boolean utility) {
        int r = dp(ctx, 8);
        Drawable normal = rounded(utility ? p.keyUtilBg : p.keyBg, dp(ctx, 1), p.border, r);
        Drawable focused = rounded(p.keyFocusedBg, dp(ctx, 2), p.focusStroke, r);
        return focusStateDrawable(normal, focused, focused);
    }

    static Drawable pillBg(Context ctx, int fill, int border) {
        return rounded(fill, border == 0 ? 0 : dp(ctx, 1), border, dp(ctx, 20));
    }

    static Drawable inputBg(Context ctx, Palette p) {
        return rounded(p.surface, dp(ctx, 1), p.border, dp(ctx, 8));
    }

    private static Button baseButton(Context ctx, String label) {
        Button b = new Button(ctx);
        b.setText(label);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setTextSize(14f);
        b.setStateListAnimator(null);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(dp(ctx, 42));
        b.setMinimumHeight(dp(ctx, 42));
        b.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 8));
        b.setGravity(Gravity.CENTER);
        b.setFocusable(true);
        b.setClickable(true);
        return b;
    }

    static Button primaryButton(Context ctx, Palette p, String label) {
        Button b = baseButton(ctx, label);
        b.setTextColor(p.onAccent);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setBackground(primaryBtnBg(ctx, p));
        return b;
    }

    static Button secondaryButton(Context ctx, Palette p, String label) {
        Button b = baseButton(ctx, label);
        b.setTextColor(p.textPrimary);
        b.setBackground(secondaryBtnBg(ctx, p));
        return b;
    }

    static Button dangerButton(Context ctx, Palette p, String label) {
        Button b = baseButton(ctx, label);
        ColorStateList textColors = new ColorStateList(
                new int[][]{
                        new int[]{android.R.attr.state_pressed},
                        new int[]{android.R.attr.state_focused},
                        StateSet.WILD_CARD
                },
                new int[]{p.dangerFocusedText, p.dangerFocusedText, p.dangerText}
        );
        b.setTextColor(textColors);
        b.setBackground(dangerBtnBg(ctx, p));
        return b;
    }

    static TextView pill(Context ctx, String text, int textColor, int fillColor, int borderColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        tv.setTextColor(textColor);
        tv.setPadding(dp(ctx, 10), dp(ctx, 4), dp(ctx, 10), dp(ctx, 4));
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(pillBg(ctx, fillColor, borderColor));
        return tv;
    }
}
