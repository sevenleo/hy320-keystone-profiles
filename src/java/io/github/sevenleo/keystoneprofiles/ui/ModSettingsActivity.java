package io.github.sevenleo.keystoneprofiles.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.sevenleo.keystoneprofiles.Prefs;
import io.github.sevenleo.keystoneprofiles.ThemeKit;
import io.github.sevenleo.keystoneprofiles.profile.Profile;
import io.github.sevenleo.keystoneprofiles.profile.ProfileApply;
import io.github.sevenleo.keystoneprofiles.profile.ProfileJson;
import io.github.sevenleo.keystoneprofiles.profile.ProfileStore;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Unified main screen for Keystone Profiles:
 * header (app identity, original-app status, Projector Settings, Theme toggle),
 * action bar (Save Current, Undo, Import, Export),
 * and a D-pad friendly profile list with inline Rename and Delete buttons
 * plus single-confirmation Apply that launches the stock Zoom screen directly.
 *
 * Built strictly on Android API 30 framework primitives; strings and icons are
 * resolved via getIdentifier (no generated R class in classes2.dex).
 */
public class ModSettingsActivity extends Activity {
    private static final int REQ_IMPORT = 1002;

    private UiKit.Palette palette;
    private TextView statusPill;
    private TextView countLabel;
    private Button btnSave;
    private Button btnUndo;
    private LinearLayout listContainer;

    private List<Profile> profiles = new ArrayList<>();
    private final List<View> rowPrimaryViews = new ArrayList<>();

    /** Profile written by the last apply/undo, until the projected image is verified to match it. */
    private Profile pendingImage = null;
    private boolean zoomOpened = false;
    private float[] projected = null;
    private boolean initialFocusDone = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeKit.apply(this);
        super.onCreate(savedInstanceState);

        boolean dark = ThemeKit.isDark(this);
        palette = UiKit.Palette.of(dark);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(palette.bg);
        root.setPadding(dp(24), dp(16), dp(24), dp(14));
        root.setClipToPadding(false);
        root.setClipChildren(false);

        root.addView(buildHeader(dark));
        root.addView(buildToolbar());
        root.addView(buildDivider());

        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding(dp(2), dp(10), dp(2), dp(8));
        listContainer.setClipToPadding(false);
        listContainer.setClipChildren(false);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setClipToPadding(false);
        scroll.addView(listContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView footer = new TextView(this);
        footer.setText(rs("mod_footer_hint"));
        footer.setTextSize(12f);
        footer.setTextColor(palette.textMuted);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        footer.setFocusable(false);
        LinearLayout.LayoutParams lpFooter = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpFooter.topMargin = dp(6);
        footer.setLayoutParams(lpFooter);
        root.addView(footer);

        setContentView(root);
    }

    private LinearLayout buildHeader(boolean dark) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lpHeader = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpHeader.bottomMargin = dp(12);
        header.setLayoutParams(lpHeader);

        int iconId = getResources().getIdentifier("ic_launcher", "mipmap", getPackageName());
        if (iconId != 0) {
            ImageView icon = new ImageView(this);
            icon.setImageResource(iconId);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams lpIcon = new LinearLayout.LayoutParams(dp(34), dp(34));
            lpIcon.rightMargin = dp(12);
            icon.setLayoutParams(lpIcon);
            header.addView(icon);
        }

        TextView title = new TextView(this);
        title.setText(rs("mod_settings_title"));
        title.setTextSize(21f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(palette.textPrimary);
        LinearLayout.LayoutParams lpTitle = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTitle.rightMargin = dp(12);
        title.setLayoutParams(lpTitle);
        header.addView(title);

        statusPill = UiKit.pill(this, "", palette.projectedText, palette.projectedBg, palette.projectedCardBorder);
        header.addView(statusPill);

        View spacer = new View(this);
        header.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        Button btnProjector = UiKit.secondaryButton(this, palette, rs("mod_btn_projector_settings_short"));
        btnProjector.setOnClickListener(v -> openProjectorSettings());
        LinearLayout.LayoutParams lpProj = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpProj.rightMargin = dp(10);
        btnProjector.setLayoutParams(lpProj);
        header.addView(btnProjector);

        String themeName = rs(dark ? "mod_theme_dark" : "mod_theme_light");
        Button btnTheme = UiKit.secondaryButton(this, palette, "Theme: " + themeName);
        btnTheme.setOnClickListener(v ->
                ThemeKit.setMode(ModSettingsActivity.this, ThemeKit.isDark(ModSettingsActivity.this) ? "light" : "dark"));
        header.addView(btnTheme);

        return header;
    }

    private LinearLayout buildToolbar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lpBar = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBar.bottomMargin = dp(12);
        bar.setLayoutParams(lpBar);

        btnSave = UiKit.primaryButton(this, palette, "+ " + rs("mod_btn_save_current"));
        btnSave.setOnClickListener(v -> saveCurrent());
        LinearLayout.LayoutParams lpSave = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpSave.rightMargin = dp(10);
        btnSave.setLayoutParams(lpSave);
        bar.addView(btnSave);

        btnUndo = UiKit.secondaryButton(this, palette, rs("mod_btn_undo_short"));
        btnUndo.setOnClickListener(v -> confirmUndo());
        LinearLayout.LayoutParams lpUndo = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpUndo.rightMargin = dp(10);
        btnUndo.setLayoutParams(lpUndo);
        bar.addView(btnUndo);

        Button btnImport = UiKit.secondaryButton(this, palette, rs("mod_btn_import"));
        btnImport.setOnClickListener(v -> doImport());
        LinearLayout.LayoutParams lpImport = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpImport.rightMargin = dp(10);
        btnImport.setLayoutParams(lpImport);
        bar.addView(btnImport);

        Button btnExport = UiKit.secondaryButton(this, palette, rs("mod_btn_export"));
        btnExport.setOnClickListener(v -> doExport());
        bar.addView(btnExport);

        View spacer = new View(this);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        countLabel = new TextView(this);
        countLabel.setTextSize(13f);
        countLabel.setTextColor(palette.textSecondary);
        countLabel.setFocusable(false);
        bar.addView(countLabel);

        return bar;
    }

    private View buildDivider() {
        View d = new View(this);
        d.setBackgroundColor(palette.divider);
        d.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
        return d;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
        refreshUndoState();
        projected = ProfileApply.projectedImage();
        profiles = ProfileStore.load(this);

        boolean willShowNotProjectedDialog = false;
        if (pendingImage != null && zoomOpened) {
            zoomOpened = false;
            if (ProfileApply.isProjected(pendingImage, projected)) {
                Toast.makeText(this,
                        rs("mod_toast_verified") + ": \"" + safeName(pendingImage) + "\"",
                        Toast.LENGTH_LONG).show();
                pendingImage = null;
            } else {
                willShowNotProjectedDialog = true;
            }
        }

        int focusIndex = (!initialFocusDone && !willShowNotProjectedDialog && !profiles.isEmpty()) ? 0 : -1;
        rebuildList(focusIndex);
        if (!initialFocusDone) {
            initialFocusDone = true;
            if (!willShowNotProjectedDialog && profiles.isEmpty()) {
                btnSave.post(() -> btnSave.requestFocus());
            }
        }

        if (willShowNotProjectedDialog && pendingImage != null) {
            final Profile retryTarget = pendingImage;
            new AlertDialog.Builder(this)
                    .setTitle(rs("mod_dlg_not_projected_title"))
                    .setMessage(rs("mod_dlg_not_projected_body") + "\n\n" + retryTarget.reapplyKeys())
                    .setPositiveButton(rs("mod_btn_open_zoom_again"), (d, w) -> {
                        zoomOpened = true;
                        if (!ProfileApply.openOriginalZoom(this)) {
                            zoomOpened = false;
                            showMessage(rs("mod_dlg_not_projected_title"), rs("mod_toast_original_missing"));
                        }
                    })
                    .setNegativeButton("Dismiss", null)
                    .show();
        }
    }

    private void refreshStatus() {
        boolean found = originalInstalled();
        if (found) {
            statusPill.setText("\u25CF " + rs("mod_status_ready_pill"));
            statusPill.setTextColor(palette.projectedText);
            statusPill.setBackground(UiKit.pillBg(this, palette.projectedBg, palette.projectedCardBorder));
        } else {
            statusPill.setText("\u25CF " + rs("mod_status_missing_pill"));
            statusPill.setTextColor(palette.warningText);
            statusPill.setBackground(UiKit.pillBg(this, palette.warningBg, 0));
        }
    }

    private void refreshUndoState() {
        boolean hasBackup = ProfileStore.loadBackup(this) != null;
        btnUndo.setAlpha(hasBackup ? 1.0f : 0.55f);
    }

    private void rebuildList(int focusIndex) {
        listContainer.removeAllViews();
        rowPrimaryViews.clear();

        int n = profiles.size();
        countLabel.setText(n == 0 ? "No profiles" : (n == 1 ? "1 profile" : n + " profiles"));

        if (n == 0) {
            listContainer.addView(buildEmptyState());
            return;
        }

        for (int i = 0; i < n; i++) {
            final int idx = i;
            final Profile p = profiles.get(i);
            final boolean active = ProfileApply.isProjected(p, projected);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setClipToPadding(false);
            row.setClipChildren(false);
            LinearLayout.LayoutParams lpRow = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpRow.bottomMargin = dp(10);
            row.setLayoutParams(lpRow);

            LinearLayout card = buildProfileCard(p, active);
            int cardId = View.generateViewId();
            card.setId(cardId);
            card.setOnClickListener(v -> confirmApply(p));

            Button btnRename = UiKit.secondaryButton(this, palette, rs("mod_btn_rename"));
            int renameId = View.generateViewId();
            btnRename.setId(renameId);
            btnRename.setMinWidth(dp(88));
            btnRename.setMinimumWidth(dp(88));
            btnRename.setOnClickListener(v -> rename(idx));
            LinearLayout.LayoutParams lpRename = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            lpRename.leftMargin = dp(8);
            btnRename.setLayoutParams(lpRename);

            Button btnDelete = UiKit.dangerButton(this, palette, rs("mod_btn_delete"));
            int deleteId = View.generateViewId();
            btnDelete.setId(deleteId);
            btnDelete.setMinWidth(dp(84));
            btnDelete.setMinimumWidth(dp(84));
            btnDelete.setOnClickListener(v -> confirmDelete(idx));
            LinearLayout.LayoutParams lpDelete = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
            lpDelete.leftMargin = dp(8);
            btnDelete.setLayoutParams(lpDelete);

            card.setNextFocusRightId(renameId);
            btnRename.setNextFocusLeftId(cardId);
            btnRename.setNextFocusRightId(deleteId);
            btnDelete.setNextFocusLeftId(renameId);

            row.addView(card);
            row.addView(btnRename);
            row.addView(btnDelete);
            listContainer.addView(row);
            rowPrimaryViews.add(card);
        }

        if (focusIndex >= 0 && focusIndex < rowPrimaryViews.size()) {
            final View target = rowPrimaryViews.get(focusIndex);
            target.post(() -> target.requestFocus());
        }
    }

    private LinearLayout buildProfileCard(Profile p, boolean active) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setFocusable(true);
        card.setClickable(true);
        card.setMinimumHeight(dp(64));
        card.setPadding(dp(12), dp(10), dp(16), dp(10));
        card.setBackground(UiKit.cardBg(this, palette, active));
        card.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        View bar = new View(this);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(active ? palette.projectedAccent : Color.TRANSPARENT);
        barBg.setCornerRadius(dp(2));
        bar.setBackground(barBg);
        LinearLayout.LayoutParams lpBar = new LinearLayout.LayoutParams(dp(4), dp(36));
        lpBar.rightMargin = dp(12);
        bar.setLayoutParams(lpBar);
        card.addView(bar);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout topLine = new LinearLayout(this);
        topLine.setOrientation(LinearLayout.HORIZONTAL);
        topLine.setGravity(Gravity.CENTER_VERTICAL);

        TextView nameTv = new TextView(this);
        nameTv.setText(safeName(p));
        nameTv.setTextSize(16.5f);
        nameTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        nameTv.setTextColor(palette.textPrimary);
        nameTv.setSingleLine(true);
        nameTv.setEllipsize(TextUtils.TruncateAt.END);
        nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topLine.addView(nameTv);

        if (active) {
            TextView badge = UiKit.pill(this, rs("mod_badge_projected"),
                    palette.projectedText, palette.projectedBg, palette.projectedCardBorder);
            LinearLayout.LayoutParams lpBadge = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lpBadge.leftMargin = dp(10);
            badge.setLayoutParams(lpBadge);
            topLine.addView(badge);
        }

        textCol.addView(topLine);

        TextView summaryTv = new TextView(this);
        summaryTv.setText(formatSummary(p));
        summaryTv.setTextSize(13f);
        summaryTv.setTextColor(palette.textSecondary);
        summaryTv.setSingleLine(true);
        summaryTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lpSum = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpSum.topMargin = dp(4);
        summaryTv.setLayoutParams(lpSum);
        textCol.addView(summaryTv);

        card.addView(textCol);
        return card;
    }

    private LinearLayout buildEmptyState() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(28), dp(28), dp(28), dp(28));
        box.setFocusable(false);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(palette.surface);
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), palette.border);
        box.setBackground(bg);

        LinearLayout.LayoutParams lpBox = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBox.topMargin = dp(18);
        box.setLayoutParams(lpBox);

        TextView title = new TextView(this);
        title.setText(rs("mod_empty_title"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(palette.textPrimary);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(title);

        TextView body = new TextView(this);
        body.setText(rs("mod_empty_body"));
        body.setTextSize(14f);
        body.setTextColor(palette.textSecondary);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lpBody = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpBody.topMargin = dp(8);
        body.setLayoutParams(lpBody);
        box.addView(body);

        return box;
    }

    private void saveCurrent() {
        final Profile live = ProfileApply.capture();
        if (live == null) {
            showMessage(rs("mod_dlg_not_saved_title"), "The current geometry could not be read.");
            return;
        }
        String liveErr = live.validate();
        if (liveErr != null) {
            showMessage(rs("mod_dlg_not_saved_title"), "The current geometry is outside the "
                    + "original app's limits: " + liveErr + ".");
            return;
        }
        projected = ProfileApply.projectedImage();
        if (!ProfileApply.isProjected(live, projected)) {
            showMessage(rs("mod_dlg_not_saved_title"), rs("mod_dlg_not_saved_body")
                    + "\n\nStored: " + formatSummary(live));
            return;
        }
        final String suggested = "Profile " + nextProfileNumber();
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(rs("mod_btn_save_current"));
        final EditText input = new EditText(this);
        b.setView(nameEditor(input, suggested));
        b.setPositiveButton("OK", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                name = "Profile " + nextProfileNumber();
            }
            Profile p = live.copy();
            p.name = name;
            profiles.add(p);
            ProfileStore.save(this, profiles);
            rebuildList(profiles.size() - 1);
            Toast.makeText(this, rs("mod_toast_saved"), Toast.LENGTH_SHORT).show();
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void rename(int position) {
        final Profile p = profiles.get(position);
        String current = safeName(p);
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Rename profile");
        final EditText input = new EditText(this);
        b.setView(nameEditor(input, current));
        b.setPositiveButton("OK", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty() || name.equals(p.name)) {
                return;
            }
            p.name = name;
            ProfileStore.save(this, profiles);
            rebuildList(position);
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void confirmApply(Profile p) {
        String err = p.validate();
        if (err != null) {
            showMessage("Not applied", "This profile is outside the original app's limits: "
                    + err + ".");
            return;
        }
        projected = ProfileApply.projectedImage();
        Profile live = ProfileApply.capture();
        if (ProfileApply.isProjected(p, projected)
                && live != null && ProfileApply.isProjected(live, projected)) {
            rebuildList(-1);
            Toast.makeText(this, "\"" + safeName(p) + "\" " + rs("mod_toast_already_active"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String divergedNote = "";
        if (live != null && !ProfileApply.isProjected(live, projected)) {
            divergedNote = "\n\n" + rs("mod_dlg_apply_diverged");
        }
        String msg = formatSummary(p)
                + "\n\n" + rs("mod_dlg_apply_backup_note")
                + divergedNote
                + "\n\n" + rs("mod_dlg_apply_zoom_hint") + " " + p.reapplyKeys() + ", then Back.";

        new AlertDialog.Builder(this)
                .setTitle("Apply \"" + safeName(p) + "\"")
                .setMessage(msg)
                .setPositiveButton(rs("mod_btn_apply_open_zoom"), (dialog, which) ->
                        applyAndOpenZoom(ProfileApply.apply(this, p), p))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void confirmUndo() {
        Profile backup = ProfileStore.loadBackup(this);
        if (backup == null) {
            showMessage(rs("mod_btn_undo_short"), "Nothing to undo.");
            return;
        }
        if (backup.name == null || backup.name.isEmpty()) {
            backup.name = "Backup";
        }
        String msg = formatSummary(backup)
                + "\n\n" + rs("mod_dlg_apply_zoom_hint") + " " + backup.reapplyKeys() + ", then Back.";

        new AlertDialog.Builder(this)
                .setTitle("Undo last apply")
                .setMessage(msg)
                .setPositiveButton(rs("mod_btn_restore_open_zoom"), (dialog, which) ->
                        applyAndOpenZoom(ProfileApply.undo(this), backup))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyAndOpenZoom(ProfileApply.Result r, Profile target) {
        refreshUndoState();
        if (!r.ok) {
            showMessage("Not applied", r.message);
            return;
        }
        projected = ProfileApply.projectedImage();
        rebuildList(-1);
        if (ProfileApply.isProjected(target, projected)) {
            pendingImage = null;
            Toast.makeText(this, "\"" + safeName(target) + "\" " + rs("mod_toast_already_active"),
                    Toast.LENGTH_SHORT).show();
            return;
        }
        pendingImage = target;
        zoomOpened = true;
        Toast.makeText(this,
                rs("mod_toast_zoom_keys") + " " + target.reapplyKeys() + ", then Back",
                Toast.LENGTH_LONG).show();
        if (!ProfileApply.openOriginalZoom(this)) {
            zoomOpened = false;
            showMessage(rs("mod_dlg_finish_title"), rs("mod_toast_original_missing"));
        }
    }

    private void confirmDelete(int position) {
        Profile p = profiles.get(position);
        new AlertDialog.Builder(this)
                .setTitle("Delete profile")
                .setMessage("Delete \"" + safeName(p) + "\"?")
                .setPositiveButton(rs("mod_btn_delete"), (dialog, which) -> {
                    profiles.remove(position);
                    ProfileStore.save(this, profiles);
                    int nextFocus = profiles.isEmpty() ? -1 : Math.min(position, profiles.size() - 1);
                    rebuildList(nextFocus);
                    if (profiles.isEmpty()) {
                        btnSave.post(() -> btnSave.requestFocus());
                    }
                    Toast.makeText(this, rs("mod_toast_deleted"), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMessage(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    /**
     * Name field plus an on-screen key grid. The system keyboard is not used: this projector's
     * Bluetooth remote sends ENTER on OK, which the system keyboard treats as "done" instead of
     * typing the selected key. Buttons take both ENTER and DPAD_CENTER as a click. The field
     * starts with the suggested name; the first key typed replaces it.
     */
    private View nameEditor(final EditText input, String suggested) {
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setShowSoftInputOnFocus(false);
        input.setTextColor(palette.textPrimary);
        input.setTextSize(16f);
        input.setPadding(dp(12), dp(8), dp(12), dp(8));
        input.setBackground(UiKit.inputBg(this, palette));
        input.setText(suggested);
        input.setSelection(0, suggested.length());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), dp(4));
        LinearLayout.LayoutParams lpInput = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpInput.bottomMargin = dp(10);
        input.setLayoutParams(lpInput);
        box.addView(input);

        final boolean[] upper = {false};
        final List<Button> letterKeys = new ArrayList<>();
        String[] rows = {"1234567890", "qwertyuiop", "asdfghjkl-", "zxcvbnm_.,"};
        for (String row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < row.length(); i++) {
                final Button k = key(String.valueOf(row.charAt(i)), false);
                k.setOnClickListener(v -> typeInto(input, k.getText().toString()));
                if (Character.isLetter(row.charAt(i))) {
                    letterKeys.add(k);
                }
                line.addView(k);
            }
            box.addView(line);
        }
        LinearLayout last = new LinearLayout(this);
        last.setOrientation(LinearLayout.HORIZONTAL);
        Button shift = key("ABC", true);
        shift.setOnClickListener(v -> {
            upper[0] = !upper[0];
            for (Button k : letterKeys) {
                String c = k.getText().toString();
                k.setText(upper[0] ? c.toUpperCase() : c.toLowerCase());
            }
            ((Button) v).setText(upper[0] ? "abc" : "ABC");
        });
        Button space = key("Space", true);
        space.setOnClickListener(v -> typeInto(input, " "));
        Button del = key("Delete", true);
        del.setOnClickListener(v -> {
            int st = input.getSelectionStart();
            int en = input.getSelectionEnd();
            Editable e = input.getText();
            if (st != en) {
                e.delete(Math.min(st, en), Math.max(st, en));
            } else if (st > 0) {
                e.delete(st - 1, st);
            }
        });
        Button clear = key("Clear", true);
        clear.setOnClickListener(v -> input.setText(""));
        for (Button k : new Button[]{shift, space, del, clear}) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) k.getLayoutParams();
            lp.weight = 2.5f;
            last.addView(k);
        }
        box.addView(last);
        if (!letterKeys.isEmpty()) {
            letterKeys.get(0).post(() -> letterKeys.get(0).requestFocus());
        }
        return box;
    }

    /** Inserts text at the cursor, replacing the selection (the pre-filled name at first). */
    private static void typeInto(EditText input, String text) {
        int st = Math.max(input.getSelectionStart(), 0);
        int en = Math.max(input.getSelectionEnd(), 0);
        input.getText().replace(Math.min(st, en), Math.max(st, en), text);
        if (input.getText().length() > 40) {
            input.getText().delete(40, input.getText().length());
        }
        input.setSelection(input.getText().length());
    }

    private Button key(String label, boolean utility) {
        Button k = new Button(this);
        k.setText(label);
        k.setAllCaps(false);
        k.setTextSize(14f);
        k.setTextColor(palette.textPrimary);
        k.setStateListAnimator(null);
        k.setBackground(UiKit.keyBtnBg(this, palette, utility));
        k.setPadding(0, dp(6), 0, dp(6));
        k.setMinWidth(0);
        k.setMinimumWidth(0);
        k.setMinHeight(dp(36));
        k.setMinimumHeight(dp(36));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        int m = dp(2);
        lp.setMargins(m, m, m, m);
        k.setLayoutParams(lp);
        return k;
    }

    /** Next free "Profile N" (largest existing Profile number + 1, never reused). */
    private int nextProfileNumber() {
        int max = 0;
        for (Profile p : profiles) {
            String n = safeName(p).trim();
            if (n.matches("Profile\\s+[0-9]+")) {
                try {
                    int v = Integer.parseInt(n.substring(n.lastIndexOf(' ') + 1));
                    if (v > max) {
                        max = v;
                    }
                } catch (NumberFormatException ignored) {
                    // non-numeric suffix falls back to not counted
                }
            }
        }
        return max + 1;
    }

    /**
     * Writes all profiles to Download/ through MediaStore (no permission needed, visible to file
     * managers). The system "save as" picker is not used: this projector has no app for it.
     */
    private void doExport() {
        String name = "keystone-profiles-" + new SimpleDateFormat(
                "yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".json";
        ContentValues cv = new ContentValues();
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
        Uri uri = null;
        try {
            uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) {
                throw new IOException("Download folder not available");
            }
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    throw new IOException("cannot open the file");
                }
                out.write(ProfileStore.exportText(this).getBytes(StandardCharsets.UTF_8));
            }
            showMessage(rs("mod_toast_exported"), profiles.size() + " profile(s) saved to "
                    + "Download/" + name + "\n\n" + rs("mod_export_hint"));
        } catch (Exception e) {
            if (uri != null) {
                getContentResolver().delete(uri, null, null);
            }
            showMessage("Export failed", String.valueOf(e.getMessage()));
        }
    }

    private void doImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        // Any type: files copied from a PC or USB drive often carry a generic MIME type.
        // The content is validated on import.
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (android.content.ActivityNotFoundException e) {
            showMessage("Import", rs("mod_import_no_picker"));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_IMPORT || resultCode != RESULT_OK || data == null
                || data.getData() == null) {
            return;
        }
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            if (in == null) {
                throw new IOException("cannot open the file");
            }
            ByteArrayOutputStream buf = new ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) >= 0) {
                buf.write(chunk, 0, n);
                if (buf.size() > 1024 * 1024) {
                    throw new IOException("file larger than 1 MB");
                }
            }
            String text = new String(buf.toByteArray(), StandardCharsets.UTF_8);
            List<Profile> imported = ProfileStore.parseImport(text);
            List<Profile> merged = ProfileJson.importMerge(profiles, imported);
            ProfileStore.save(this, merged);
            profiles = ProfileStore.load(this);
            rebuildList(profiles.isEmpty() ? -1 : 0);
            showMessage(rs("mod_toast_imported"), imported.size() + " profile(s) added. "
                    + "Names already in the list get a number, for example \"Living room (2)\".");
        } catch (Exception e) {
            showMessage("Import failed", "Nothing was imported: " + e.getMessage());
        }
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

    private int dp(int value) {
        return UiKit.dp(this, value);
    }

    private static String safeName(Profile p) {
        return (p == null || p.name == null) ? "" : p.name;
    }

    private static String formatSummary(Profile p) {
        StringBuilder sb = new StringBuilder();
        sb.append("Zoom ").append(p.zoom).append('%');
        sb.append("  \u00B7  H ").append(signedDeg(p.horizontal));
        sb.append("  \u00B7  V ").append(signedDeg(p.vertical));
        if (p.rotation != 0) {
            sb.append("  \u00B7  Rot ").append(signedDeg(p.rotation));
        }
        if (hasCustomCorners(p)) {
            sb.append("  \u00B7  Custom corners");
        }
        return sb.toString();
    }

    private static String signedDeg(int deg) {
        return (deg > 0 ? "+" : "") + deg + "\u00B0";
    }

    private static boolean hasCustomCorners(Profile p) {
        if (p.corners == null) {
            return false;
        }
        for (int c : p.corners) {
            if (c != 0) {
                return true;
            }
        }
        return false;
    }

    /** Resolve a string resource by name (no R class available). Falls back to the raw name. */
    private String rs(String name) {
        int id = getResources().getIdentifier(name, "string", getPackageName());
        if (id != 0) {
            return getString(id);
        }
        return name;
    }
}
