package io.github.sevenleo.keystoneprofiles.profile;

import android.content.Context;
import android.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Persists the profile list to {@code filesDir/profiles.json}.
 */
public final class ProfileStore {
    private static final String TAG = "KeystoneProfiles";
    private static final String FILE_NAME = "profiles.json";
    private static final String BACKUP_FILE = "backup.json";

    private ProfileStore() { }

    public static List<Profile> load(Context ctx) {
        File f = new File(ctx.getFilesDir(), FILE_NAME);
        if (!f.exists()) {
            return new java.util.ArrayList<>();
        }
        byte[] data = new byte[(int) f.length()];
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            int total = 0;
            while (total < data.length) {
                int n = in.read(data, total, data.length - total);
                if (n < 0) break;
                total += n;
            }
            if (total < data.length) {
                byte[] trimmed = new byte[total];
                System.arraycopy(data, 0, trimmed, 0, total);
                data = trimmed;
            }
            return ProfileJson.decodeAll(new String(data, StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.w(TAG, "failed to load profiles", e);
            return new java.util.ArrayList<>();
        } finally {
            if (in != null) {
                try { in.close(); } catch (Exception ignored) { }
            }
        }
    }

    public static void save(Context ctx, List<Profile> profiles) {
        String text = ProfileJson.encodeAll(profiles);
        File f = new File(ctx.getFilesDir(), FILE_NAME);
        File tmp = new File(ctx.getFilesDir(), FILE_NAME + ".tmp");
        OutputStream out = null;
        try {
            out = new FileOutputStream(tmp);
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
            out.close();
            out = null;
            java.nio.file.Files.move(tmp.toPath(), f.toPath(),
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Log.w(TAG, "failed to save profiles", e);
        } finally {
            if (out != null) {
                try { out.close(); } catch (Exception ignored) { }
            }
            try { tmp.delete(); } catch (Exception ignored) { }
        }
    }

    public static String exportText(Context ctx) {
        List<Profile> profiles = load(ctx);
        return ProfileJson.encodeAll(profiles);
    }

    public static List<Profile> parseImport(String text) {
        return ProfileJson.decodeImport(text);
    }

    /** Stores the geometry that was live before the last apply (for Undo). */
    public static boolean saveBackup(Context ctx, Profile p) {
        File f = new File(ctx.getFilesDir(), BACKUP_FILE);
        try (OutputStream out = new FileOutputStream(f)) {
            out.write(ProfileJson.encode(p).getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Exception e) {
            Log.w(TAG, "failed to save backup", e);
            return false;
        }
    }

    /** The geometry saved by the last apply, or null when there is none. */
    public static Profile loadBackup(Context ctx) {
        File f = new File(ctx.getFilesDir(), BACKUP_FILE);
        if (!f.exists()) {
            return null;
        }
        try {
            byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
            return ProfileJson.decode(new String(data, StandardCharsets.UTF_8));
        } catch (Exception e) {
            Log.w(TAG, "failed to load backup", e);
            return null;
        }
    }
}
