package io.github.sevenleo.keystoneprofiles.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import io.github.sevenleo.keystoneprofiles.Prefs;
import io.github.sevenleo.keystoneprofiles.ThemeKit;
import io.github.sevenleo.keystoneprofiles.profile.Profile;
import io.github.sevenleo.keystoneprofiles.profile.ProfileApply;
import io.github.sevenleo.keystoneprofiles.profile.ProfileJson;
import io.github.sevenleo.keystoneprofiles.profile.ProfileStore;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Configuration profile list: save current, load/apply on tap, delete on long press,
 * import/export via Storage Access Framework (no storage permissions needed).
 * Strings resolved by name via getIdentifier (no R class for our package).
 */
public class ProfileListActivity extends Activity {
    private static final int REQ_IMPORT = 1002;

    private ListView listView;
    private ProfileAdapter adapter;
    private List<Profile> profiles;
    /** Profile written by the last apply, until the projected image is seen to match it. */
    private Profile pendingImage = null;
    private boolean zoomOpened = false;
    private float[] projected = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeKit.apply(this);
        super.onCreate(savedInstanceState);

        boolean dark = "dark".equals(Prefs.getThemeMode(this));
        int textColor = dark ? Color.parseColor("#EEEEEE") : Color.parseColor("#222222");
        int bgColor = dark ? Color.parseColor("#FF121212") : Color.parseColor("#FFFFFFFF");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 16, 16, 16);
        root.setBackgroundColor(bgColor);

        TextView title = new TextView(this);
        title.setText(rs("mod_profiles_title"));
        title.setTextSize(20f);
        title.setTextColor(textColor);
        LinearLayout.LayoutParams lpTitle = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpTitle.bottomMargin = 12;
        title.setLayoutParams(lpTitle);
        root.addView(title);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        Button btnSave = button(rs("mod_btn_save_current"), textColor, bgColor);
        btnSave.setOnClickListener(v -> saveCurrent());
        Button btnImport = button(rs("mod_btn_import"), textColor, bgColor);
        btnImport.setOnClickListener(v -> doImport());
        Button btnExport = button(rs("mod_btn_export"), textColor, bgColor);
        btnExport.setOnClickListener(v -> doExport());
        bar.addView(btnSave);
        bar.addView(btnImport);
        bar.addView(btnExport);
        root.addView(bar);

        listView = new ListView(this);
        listView.setDividerHeight(1);
        reloadList();
        listView.setOnItemClickListener((parent, view, position, id) -> showActions(position));
        listView.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDelete(position);
            return true;
        });
        root.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams lpRow = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lpRow.topMargin = 12;
        bottomRow.setLayoutParams(lpRow);

        Button btnUndo = button(rs("mod_btn_undo"), textColor, bgColor);
        btnUndo.setOnClickListener(v -> confirmUndo());
        LinearLayout.LayoutParams lpUndo = (LinearLayout.LayoutParams) btnUndo.getLayoutParams();
        lpUndo.rightMargin = 16;

        bottomRow.addView(btnUndo);
        Button back = button("Back", textColor, bgColor);
        back.setOnClickListener(v -> finish());
        bottomRow.addView(back);

        root.addView(bottomRow);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        projected = ProfileApply.projectedImage();
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        if (pendingImage != null && zoomOpened) {
            zoomOpened = false;
            if (ProfileApply.isProjected(pendingImage, projected)) {
                showMessage(rs("mod_dlg_verified_title"),
                        "\"" + pendingImage.name + "\" " + rs("mod_dlg_verified_body"));
                pendingImage = null;
            } else {
                showMessage(rs("mod_dlg_not_projected_title"), rs("mod_dlg_not_projected_body")
                        + "\n\n" + pendingImage.reapplyKeys());
            }
        }
    }

    private void reloadList() {
        profiles = ProfileStore.load(this);
        adapter = new ProfileAdapter(this, profiles);
        listView.setAdapter(adapter);
    }

    private void saveCurrent() {
        // Capture and check first: only a geometry that is really on screen may be saved.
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
                    + "\n\nStored: zoom=" + live.zoom + " h=" + live.horizontal
                    + " v=" + live.vertical);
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
            adapter.notifyDataSetChanged();
            Toast.makeText(this, rs("mod_toast_saved"), Toast.LENGTH_SHORT).show();
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    /** Per-profile menu: every action is a visible button, reachable with the remote. */
    private void showActions(int position) {
        Profile p = profiles.get(position);
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(p.name == null ? "" : p.name);
        b.setItems(new String[]{"Apply", "Rename", "Delete"}, (dialog, which) -> {
            if (which == 0) {
                confirmApply(p);
            } else if (which == 1) {
                rename(position);
            } else {
                confirmDelete(position);
            }
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void rename(int position) {
        final Profile p = profiles.get(position);
        String current = p.name == null ? "" : p.name;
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
            adapter.notifyDataSetChanged();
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
        String note = "";
        if (live != null && !ProfileApply.isProjected(live, projected)) {
            note = "\n\n" + rs("mod_dlg_apply_diverged");
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Apply profile");
        b.setMessage("Apply \"" + p.name + "\"? The current geometry is saved first, so Undo "
                + "can bring it back." + note);
        b.setPositiveButton("Apply", (dialog, which) -> showResult(ProfileApply.apply(this, p), p));
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    private void confirmUndo() {
        Profile backup = ProfileStore.loadBackup(this);
        if (backup == null) {
            showMessage("Undo", "Nothing to undo.");
            return;
        }
        if (backup.name == null || backup.name.isEmpty()) {
            backup.name = "Backup";
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Undo last apply");
        b.setMessage("Restore the geometry from before the last apply (zoom=" + backup.zoom
                + " h=" + backup.horizontal + " v=" + backup.vertical + ")?");
        b.setPositiveButton("Restore", (dialog, which) ->
                showResult(ProfileApply.undo(this), backup));
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    /** On success, explains the one step left and offers to open the original Zoom screen. */
    private void showResult(ProfileApply.Result r, Profile target) {
        if (!r.ok) {
            showMessage("Not applied", r.message);
            return;
        }
        projected = ProfileApply.projectedImage();
        adapter.notifyDataSetChanged();
        if (ProfileApply.isProjected(target, projected)) {
            pendingImage = null;
            showMessage(rs("mod_dlg_verified_title"), "\"" + target.name + "\" "
                    + rs("mod_dlg_already_projected"));
            return;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(rs("mod_dlg_finish_title"));
        b.setMessage(r.message + "\n\n" + rs("mod_dlg_finish_body") + "\n\n"
                + target.reapplyKeys());
        pendingImage = target;
        b.setPositiveButton(rs("mod_btn_open_zoom"), (dialog, which) -> {
            zoomOpened = true;
            if (!ProfileApply.openOriginalZoom(this)) {
                zoomOpened = false;
                Toast.makeText(this, rs("mod_toast_original_missing"), Toast.LENGTH_LONG).show();
            }
        });
        b.setNegativeButton("Later", null);
        b.show();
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
    private android.view.View nameEditor(final EditText input, String suggested) {
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        input.setShowSoftInputOnFocus(false);
        input.setText(suggested);
        input.setSelection(0, suggested.length());

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24, 8, 24, 0);
        box.addView(input);

        final boolean[] upper = {false};
        final java.util.List<Button> letterKeys = new java.util.ArrayList<>();
        String[] rows = {"1234567890", "qwertyuiop", "asdfghjkl-", "zxcvbnm_.,"};
        for (String row : rows) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < row.length(); i++) {
                final Button k = key(String.valueOf(row.charAt(i)));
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
        Button shift = key("ABC");
        shift.setOnClickListener(v -> {
            upper[0] = !upper[0];
            for (Button k : letterKeys) {
                String c = k.getText().toString();
                k.setText(upper[0] ? c.toUpperCase() : c.toLowerCase());
            }
            ((Button) v).setText(upper[0] ? "abc" : "ABC");
        });
        Button space = key("Space");
        space.setOnClickListener(v -> typeInto(input, " "));
        Button del = key("Delete");
        del.setOnClickListener(v -> {
            int st = input.getSelectionStart();
            int en = input.getSelectionEnd();
            android.text.Editable e = input.getText();
            if (st != en) {
                e.delete(Math.min(st, en), Math.max(st, en));
            } else if (st > 0) {
                e.delete(st - 1, st);
            }
        });
        Button clear = key("Clear");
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

    private Button key(String label) {
        Button k = new Button(this);
        k.setText(label);
        k.setAllCaps(false);
        k.setTextSize(15f);
        k.setPadding(0, 0, 0, 0);
        k.setMinWidth(0);
        k.setMinimumWidth(0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        k.setLayoutParams(lp);
        return k;
    }

    /** Next free "Profile N" (largest existing Profile number + 1, never reused). */
    private int nextProfileNumber() {
        int max = 0;
        for (Profile p : profiles) {
            String n = p.name == null ? "" : p.name.trim();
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

    private void confirmDelete(int position) {
        Profile p = profiles.get(position);
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("Delete profile");
        b.setMessage("Delete \"" + (p.name == null ? "" : p.name) + "\"?");
        b.setPositiveButton("Delete", (dialog, which) -> {
            profiles.remove(position);
            ProfileStore.save(this, profiles);
            adapter.notifyDataSetChanged();
            Toast.makeText(this, rs("mod_toast_deleted"), Toast.LENGTH_SHORT).show();
        });
        b.setNegativeButton("Cancel", null);
        b.show();
    }

    /**
     * Writes all profiles to Download/ through MediaStore (no permission needed, visible to file
     * managers). The system "save as" picker is not used: this projector has no app for it.
     */
    private void doExport() {
        String name = "keystone-profiles-" + new java.text.SimpleDateFormat(
                "yyyyMMdd-HHmmss", java.util.Locale.US).format(new java.util.Date()) + ".json";
        android.content.ContentValues cv = new android.content.ContentValues();
        cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
        cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/json");
        cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                android.os.Environment.DIRECTORY_DOWNLOADS);
        Uri uri = null;
        try {
            uri = getContentResolver().insert(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) {
                throw new java.io.IOException("Download folder not available");
            }
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null) {
                    throw new java.io.IOException("cannot open the file");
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
                throw new java.io.IOException("cannot open the file");
            }
            java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int n;
            while ((n = in.read(chunk)) >= 0) {
                buf.write(chunk, 0, n);
                if (buf.size() > 1024 * 1024) {
                    throw new java.io.IOException("file larger than 1 MB");
                }
            }
            String text = new String(buf.toByteArray(), StandardCharsets.UTF_8);
            List<Profile> imported = ProfileStore.parseImport(text);
            List<Profile> merged = ProfileJson.importMerge(profiles, imported);
            ProfileStore.save(this, merged);
            reloadList();
            showMessage(rs("mod_toast_imported"), imported.size() + " profile(s) added. "
                    + "Names already in the list get a number, for example \"Living room (2)\".");
        } catch (Exception e) {
            showMessage("Import failed", "Nothing was imported: " + e.getMessage());
        }
    }

    private Button button(String label, int textColor, int bgColor) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(textColor);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.leftMargin = 6;
        lp.rightMargin = 6;
        lp.topMargin = 8;
        b.setLayoutParams(lp);
        return b;
    }

    /** Resolve a string resource by name (no R class available). Falls back to the raw name. */
    private String rs(String name) {
        int id = getResources().getIdentifier(name, "string", getPackageName());
        if (id != 0) {
            return getString(id);
        }
        return name;
    }

    private class ProfileAdapter extends ArrayAdapter<Profile> {
        ProfileAdapter(Activity ctx, List<Profile> profiles) {
            super(ctx, 0, profiles);
        }

        @Override
        public android.view.View getView(int position, android.view.View convertView, ViewGroup parent) {
            TextView tv;
            if (convertView == null) {
                tv = new TextView(getContext());
                tv.setPadding(12, 14, 12, 14);
            } else {
                tv = (TextView) convertView;
            }
            Profile p = getItem(position);
            String summary = "zoom=" + p.zoom + " rot=" + p.rotation + " h=" + p.horizontal
                    + " v=" + p.vertical
                    + (ProfileApply.isProjected(p, projected) ? "   " + rs("mod_row_projected") : "");
            tv.setText((p.name == null ? "" : p.name) + "   |   " + summary);
            boolean dark = "dark".equals(Prefs.getThemeMode(getContext()));
            tv.setTextColor(dark ? Color.parseColor("#EEEEEE") : Color.parseColor("#222222"));
            return tv;
        }
    }
}
