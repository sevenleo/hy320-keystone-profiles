package io.github.sevenleo.keystoneprofiles.sys;

import android.os.Parcel;
import android.os.IBinder;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Bridge that replaces SetTrapezoid.writeParcelToFlinger (project-side; the
 * smali-based Transform 6 patch is no longer needed for this path).
 *
 * Sends one keystone/zoom corner-delta update to SurfaceFlinger via the
 * SetTrapezoid transaction (code 1050 / 0x41A; parcel = interface token +
 * 8 floats only), from uid 1000/system when available, otherwise through a
 * root helper (`su 0 ...`) that also mirrors persist.display.keystone_* props.
 * try/catch everywhere for hidden-API restrictions on ServiceManager.getService —
 * // ponytail: [limitation and upgrade path: reflection may break on future AOSP strengthening of hidden-API enforcement; fallback is the root path]
 */
public final class FlingerBridge {
    private static final String TAG = "FlingerBridge";

    private static final String SF_INTERFACE_TOKEN = "android.ui.ISurfaceComposer";
    private static final int SF_SET_TRAPEZOID_CODE = 0x41a; // 1050 decimal
    private static final String[] PROP_KEYS = {
            "persist.display.keystone_lbx",
            "persist.display.keystone_lby",
            "persist.display.keystone_ltx",
            "persist.display.keystone_lty",
            "persist.display.keystone_rtx",
            "persist.display.keystone_rty",
            "persist.display.keystone_rbx",
            "persist.display.keystone_rby",
    };

    private FlingerBridge() { }

    /**
     * Send one keystone/zoom corner-delta update to SurfaceFlinger.
     * raw: corner values in the SetTrapezoid array order; the parcel floats
     * must be |raw[i]|*0.001f. Mirrors persist.display.keystone_* to the raw
     * String form ({@code String.valueOf(float)}).
     */
    public static void send(float[] raw) {
        if (raw == null || raw.length < 8) {
            Log.i(TAG, "send(): invalid input, need float[8], got "
                    + (raw == null ? "null" : "len=" + raw.length));
            return;
        }
        float[] f = new float[8];
        int[] bits = new int[8];
        for (int i = 0; i < 8; i++) {
            f[i] = Math.abs(raw[i]) * 0.001f;
            bits[i] = Float.floatToIntBits(f[i]);
        }
        try {
            if (tryDirectTransact(f)) {
                mirrorProps(raw);
                return;
            }
        } catch (Throwable t) {
            Log.i(TAG, "direct transact path failed: " + t);
        }
        trySuPath(raw, bits);
    }

    /** Reflective ServiceManager + Binder.transact path (uid 1000/system). */
    private static boolean tryDirectTransact(float[] f) {
        try {
            Class<?> sm = Class.forName("android.os.ServiceManager");
            Method getService = sm.getMethod("getService", String.class);
            IBinder binder = (IBinder) getService.invoke(null, "SurfaceFlinger");
            if (binder == null) {
                Log.i(TAG, "SurfaceFlinger binder not reachable from this uid");
                return false;
            }
            Parcel data = Parcel.obtain();
            try {
                data.writeInterfaceToken(SF_INTERFACE_TOKEN);
                for (int i = 0; i < 8; i++) {
                    data.writeFloat(f[i]);
                }
                binder.transact(SF_SET_TRAPEZOID_CODE, data, null, 0);
            } finally {
                data.recycle();
            }
            Log.i(TAG, "direct binder transact 1050 ok");
            return true;
        } catch (Throwable t) {
            Log.i(TAG, "direct binder transact blocked: " + t);
            return false;
        }
    }

    /** Root helper: one service call + prop mirrors through `su 0 sh -c <inner>`. */
    private static void trySuPath(float[] raw, int[] bits) {
        StringBuilder sb = new StringBuilder("service call SurfaceFlinger 1050");
        for (int i = 0; i < 8; i++) {
            sb.append(" i32 ").append(bits[i]);
        }
        for (int i = 0; i < 8; i++) {
            sb.append("; setprop ").append(PROP_KEYS[i]).append(' ').append(String.valueOf(raw[i]));
        }
        String inner = sb.toString();
        try {
            Process p = Runtime.getRuntime().exec(
                    new String[]{"su", "0", "sh", "-c", inner});
            StringBuilder out = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    out.append(line).append('\n');
                }
            }
            int code = p.waitFor();
            String result = out.toString().trim();
            String cut = result.length() > 120 ? result.substring(0, 120) : result;
            Log.i(TAG, "su result (code=" + code + "):" + cut);
        } catch (Throwable t) {
            Log.e(TAG, "su path failed: " + t);
        }
    }

    /**
     * Mirror persist.display.keystone_* using raw String values (kept last so a
     * failed foreground reflects in props only after a successful push).
     */
    private static void mirrorProps(float[] raw) {
        try {
            Class<?> propsCls = Class.forName("io.github.sevenleo.keystoneprofiles.Props");
            Method set = propsCls.getMethod("set", String.class, String.class);
            for (int i = 0; i < 8; i++) {
                set.invoke(null, PROP_KEYS[i], String.valueOf(raw[i]));
            }
        } catch (Throwable t) {
            Log.e(TAG, "prop mirror failed: " + t);
        }
    }
}
