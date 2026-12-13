package io.github.sevenleo.keystoneprofiles;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;

/**
 * Privileged system-property access with a root fallback.
 *
 * Tries the hidden {@code android.os.SystemProperties.set} via reflection first
 * (works on platform-privileged builds). On failure falls back to {@code su -c
 * setprop <key> <value>}. Results are cached so the expensive reflective path is
 * not retried on every keystroke.
 */
public final class Props {
    private static final String TAG = "KeystoneProfiles";
    private static Boolean directOk = null; // null = untested
    private static Method setMethod = null;
    private static Method getMethod = null;

    private Props() { }

    public static void set(String key, String value) {
        if (tryDirectSet(key, value)) {
            return;
        }
        if (trySuSet(key, value)) {
            return;
        }
        lastError = "failed to set " + key;
        Log.e(TAG, lastError);
    }

    public static String get(String key) {
        String v = tryDirectGet(key);
        if (v != null) {
            return v;
        }
        v = tryGetprop(key);
        if (v != null) {
            return v;
        }
        lastError = "failed to get " + key;
        Log.e(TAG, lastError);
        return "";
    }

    public static void setInt(String key, int value) {
        set(key, String.valueOf(value));
    }

    /**
     * Writes through the hidden SystemProperties.set only: never spawns su. Returns false when
     * the platform refuses; callers must read the value back to know whether it was stored.
     */
    public static boolean setDirect(String key, String value) {
        try {
            if (setMethod == null) {
                Class<?> cls = Class.forName("android.os.SystemProperties");
                setMethod = cls.getMethod("set", String.class, String.class);
            }
            setMethod.invoke(null, key, value);
            return true;
        } catch (Throwable t) {
            lastError = "set " + key + " refused: " + t;
            Log.w(TAG, lastError);
            return false;
        }
    }

    public static String lastError() {
        return lastError;
    }

    private static volatile String lastError = null;

    private static boolean tryDirectSet(String key, String value) {
        if (directOk == Boolean.FALSE) {
            return false;
        }
        try {
            if (setMethod == null) {
                Class<?> cls = Class.forName("android.os.SystemProperties");
                setMethod = cls.getMethod("set", String.class, String.class);
            }
            setMethod.invoke(null, key, value);
            directOk = true;
            return true;
        } catch (Throwable t) {
            directOk = false;
            Log.w(TAG, "direct SystemProperties.set blocked: " + t);
            return false;
        }
    }

    private static String tryDirectGet(String key) {
        try {
            if (getMethod == null) {
                Class<?> cls = Class.forName("android.os.SystemProperties");
                getMethod = cls.getMethod("get", String.class);
            }
            Object r = getMethod.invoke(null, key);
            return r == null ? "" : String.valueOf(r);
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean trySuSet(String key, String value) {
        try {
            // Shell-escape single quotes inside key/value.
            // This device's busybox-style su rejects `-c`; use root syntax `su 0 <cmd>`.
            String inner = "setprop '" + esc(key) + "' '" + esc(value) + "'";
            Process p = new ProcessBuilder(
                    "su", "0", "sh", "-c", inner)
                    .redirectErrorStream(true)
                    .start();
            String out = readFully(p.getInputStream());
            int code = p.waitFor();
            if (code == 0) {
                return true;
            }
            Log.w(TAG, "su setprop failed code=" + code + " out=" + out);
            return false;
        } catch (Throwable t) {
            Log.w(TAG, "su setprop unavailable: " + t);
            return false;
        }
    }

    private static String tryGetprop(String key) {
        try {
            Process p = new ProcessBuilder("getprop", key)
                    .redirectErrorStream(true)
                    .start();
            int code = p.waitFor();
            if (code == 0) {
                return readFully(p.getInputStream()).trim();
            }
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String esc(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("'", "'\\''");
    }

    private static String readFully(java.io.InputStream in) throws java.io.IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"))) {
            char[] buf = new char[1024];
            int n;
            while ((n = r.read(buf)) >= 0) {
                sb.append(buf, 0, n);
            }
        }
        return sb.toString();
    }
}
