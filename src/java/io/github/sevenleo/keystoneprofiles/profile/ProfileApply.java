package io.github.sevenleo.keystoneprofiles.profile;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import io.github.sevenleo.keystoneprofiles.Props;

/**
 * Reads and writes the twelve source geometry properties of the original keystone app.
 *
 * The mod never moves the image itself: only the original app (uid 1000) may call
 * SurfaceFlinger. Applying a profile writes the allowlisted properties, checks them by reading
 * them back, and leaves the image update to the original Zoom screen, where one key press
 * recomputes the whole geometry from these properties.
 */
public final class ProfileApply {
    private static final String TAG = "KeystoneProfiles";

    public static final String ORIGINAL_PACKAGE = "com.softwinner.tcorrection";
    private static final String ORIGINAL_ZOOM = "com.softwinner.tcorrection.projection.ZoomActivity";
    private static final String AUTO_KEYSTONE = "persist.sys.auto.trapezoid";

    /** The only properties this app ever writes (index order of SetTrapezoid.getKeyStoneParame). */
    private static final String[] KEYS = {
        "persist.cus.keystone.lbx",
        "persist.cus.keystone.lby",
        "persist.cus.keystone.ltx",
        "persist.cus.keystone.lty",
        "persist.cus.keystone.rbx",
        "persist.cus.keystone.rby",
        "persist.cus.keystone.rtx",
        "persist.cus.keystone.rty",
        "persist.keystone.zoom.percent",
        "persist.keystone.rotation.degree",
        "persist.keystone.horizontal.degree",
        "persist.keystone.vertical.degree"
    };
    /** Defaults the original uses when a property is unset. */
    private static final int[] DEFAULTS = {0, 0, 0, 0, 0, 0, 0, 0, 100, 0, 0, 0};

    /** Outcome of an apply or undo. */
    public static final class Result {
        public final boolean ok;
        public final String message;

        Result(boolean ok, String message) {
            this.ok = ok;
            this.message = message;
        }
    }

    private ProfileApply() { }

    /** Live geometry as a profile (name empty), or null when a property holds a non-integer. */
    public static Profile capture() {
        int[] v = new int[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) {
            String s = Props.get(KEYS[i]).trim();
            if (s.isEmpty()) {
                v[i] = DEFAULTS[i];
                continue;
            }
            try {
                v[i] = Integer.parseInt(s);
            } catch (NumberFormatException e) {
                Log.w(TAG, KEYS[i] + " is not an integer: " + s);
                return null;
            }
        }
        int[] corners = new int[8];
        System.arraycopy(v, 0, corners, 0, 8);
        return new Profile("", corners, v[8], v[9], v[10], v[11], isAutoKeystoneOn());
    }

    /** The eight corner values the original last sent to SurfaceFlinger, or null if unreadable. */
    public static float[] projectedImage() {
        String[] raw = new String[8];
        for (int i = 0; i < 8; i++) {
            raw[i] = Props.get(Geometry.MIRROR_KEYS[i]);
        }
        return Geometry.parse(raw);
    }

    /** True when the projector is showing exactly this profile's geometry. */
    public static boolean isProjected(Profile p, float[] image) {
        return p != null && p.validate() == null
                && Geometry.same(Geometry.mirrors(p, isPro()), image);
    }

    private static boolean isPro() {
        return "PRO".equals(Props.get("ro.jm.model.name").trim());
    }

    public static boolean isAutoKeystoneOn() {
        String v = Props.get(AUTO_KEYSTONE).trim();
        return Boolean.parseBoolean(v) || "1".equals(v);
    }

    /** Validates and writes a profile, after backing up the live geometry for Undo. */
    public static Result apply(Context ctx, Profile p) {
        if (p == null) {
            return new Result(false, "Nothing to apply.");
        }
        String err = p.validate();
        if (err != null) {
            return new Result(false, "Not applied: " + err + ".");
        }
        return write(ctx, p);
    }

    /** Writes back the geometry saved before the last apply (it came from the device itself). */
    public static Result undo(Context ctx) {
        Profile backup = ProfileStore.loadBackup(ctx);
        if (backup == null) {
            return new Result(false, "Nothing to undo.");
        }
        return write(ctx, backup);
    }

    private static Result write(Context ctx, Profile p) {
        if (isAutoKeystoneOn()) {
            return new Result(false, "Not applied: auto keystone is on. Turn it off in the "
                    + "original app first, or it will overwrite the corners.");
        }
        Profile before = capture();
        if (before == null) {
            return new Result(false, "Not applied: the current geometry could not be read.");
        }
        if (!ProfileStore.saveBackup(ctx, before)) {
            return new Result(false, "Not applied: the backup could not be saved.");
        }
        if (writeAndVerify(values(p))) {
            return new Result(true, "Saved to the projector settings.");
        }
        if (writeAndVerify(values(before))) {
            return new Result(false, "Not applied: the projector refused the change. "
                    + "The previous values were restored.");
        }
        return new Result(false, "Write failed and the previous values could not be restored. "
                + "Use Undo, or the recovery steps in the README.");
    }

    private static int[] values(Profile p) {
        int[] v = new int[KEYS.length];
        System.arraycopy(p.corners, 0, v, 0, 8);
        v[8] = p.zoom;
        v[9] = p.rotation;
        v[10] = p.horizontal;
        v[11] = p.vertical;
        return v;
    }

    /** Writes every key, then reads every key back; true only if all match. */
    private static boolean writeAndVerify(int[] v) {
        for (int i = 0; i < KEYS.length; i++) {
            Props.setDirect(KEYS[i], String.valueOf(v[i]));
        }
        for (int i = 0; i < KEYS.length; i++) {
            if (!String.valueOf(v[i]).equals(Props.get(KEYS[i]).trim())) {
                Log.w(TAG, "read-back mismatch on " + KEYS[i]);
                return false;
            }
        }
        return true;
    }

    /** Opens the original app's Zoom screen; returns false when it cannot be started. */
    public static boolean openOriginalZoom(Activity a) {
        try {
            Intent i = new Intent();
            i.setClassName(ORIGINAL_PACKAGE, ORIGINAL_ZOOM);
            a.startActivity(i);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "cannot open original Zoom screen: " + e);
            return false;
        }
    }
}
