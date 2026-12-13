package io.github.sevenleo.keystoneprofiles.profile;

/**
 * Pure-Java copy of the original app's SetTrapezoid.setzoomrotate/matrix_transform. Given a
 * profile, it returns the eight corner values the original sends to SurfaceFlinger and then
 * stores as persist.display.keystone_* (order lbx, lby, ltx, lty, rtx, rty, rbx, rby).
 * Comparing them with those properties tells whether a profile is what is projected now.
 * Checked bit-exact against two geometries read from the device.
 */
public final class Geometry {
    /** Mirror property names, in output order. */
    public static final String[] MIRROR_KEYS = {
        "persist.display.keystone_lbx",
        "persist.display.keystone_lby",
        "persist.display.keystone_ltx",
        "persist.display.keystone_lty",
        "persist.display.keystone_rtx",
        "persist.display.keystone_rty",
        "persist.display.keystone_rbx",
        "persist.display.keystone_rby"
    };

    private Geometry() { }

    /** @param pro true when ro.jm.model.name is "PRO" (other constants in the original). */
    public static float[] mirrors(Profile p, boolean pro) {
        int zoom = p.zoom;
        int h = p.horizontal;
        int v = p.vertical;
        int av = Math.abs(v);
        double d;
        double dAbs = 0.61d;
        float f;
        if (pro) {
            float f2 = 9.2f;
            double d5 = 0.00708d;
            if (av >= 48) {
                f2 = 6.9f;
            } else if (av >= 43) {
                f2 = 7.0f;
            } else if (av >= 33) {
                d5 = 0.00722d;
                f2 = 8.1f;
            } else {
                d5 = av >= 19 ? 0.00675d : 0.00425d;
            }
            f = f2;
            d = 0.0055d;
            dAbs = 1.0d - (d5 * (double) av);
        } else {
            d = 0.0044d;
            if (av >= 48) {
                dAbs = 0.514d;
                f = 6.0f;
            } else if (av >= 43) {
                dAbs = 0.524d;
                f = 6.5f;
            } else if (av >= 33) {
                dAbs = 0.574d;
                f = 7.5f;
            } else {
                f = av >= 25 ? 8.6f : 9.0f;
            }
        }
        double scale = zoom * 0.01d;
        double hFactor = (100.0d - Math.abs(h) * 1.0d) * 0.01d;
        double vFactor = (100.0d - (av * (dAbs - (d * (double) (100 - zoom))))) * 0.01d;
        float f3 = f * ((float) (((1.0d - scale) * (pro ? 1.4d : 1.7d)) + 1.0d));
        double cos = Math.cos(Math.toRadians(-p.rotation));
        double sin = Math.sin(Math.toRadians(-p.rotation));
        double m00 = cos * scale;
        double m01 = sin * scale;
        double m10 = -sin * scale;
        double m11 = cos * scale;

        int[] c = p.corners; // lbx, lby, ltx, lty, rbx, rby, rtx, rty
        double ltx = c[2] - 500.0d;
        double lty = 500.0d - c[3];
        double rtx = 500.0d - c[6];
        double rty = 500.0d - c[7];
        double lbx = c[0] - 500.0d;
        double lby = c[1] - 500.0d;
        double rbx = 500.0d - c[4];
        double rby = c[5] - 500.0d;

        double qLtx = m00 * ltx + m10 * lty;
        double qLty = ltx * m01 + lty * m11;
        double qRtx = rtx * m00 + m10 * rty;
        double qRty = rtx * m01 + rty * m11;
        double qLbx = m00 * lbx + m10 * lby;
        double qLby = lbx * m01 + lby * m11;
        double qRbx = m00 * rbx + m10 * rby;
        double qRby = rbx * m01 + rby * m11;
        if (h >= 0) {
            qLtx *= hFactor;
            qLty *= hFactor;
            qLbx *= hFactor;
            qLby *= hFactor;
        } else {
            qRtx *= hFactor;
            qRty *= hFactor;
            qRbx *= hFactor;
            qRby *= hFactor;
        }
        if (v >= 0) {
            qLtx *= vFactor;
            qLty *= vFactor;
            qRtx *= vFactor;
            qRty *= vFactor;
        } else {
            qLbx *= vFactor;
            qLby *= vFactor;
            qRbx *= vFactor;
            qRby *= vFactor;
        }
        float[] a = new float[8];
        a[0] = (float) (qLbx + 500.0d);
        a[1] = (float) (qLby + 500.0d);
        a[2] = (float) (qLtx + 500.0d);
        a[3] = (float) (500.0d - qLty);
        a[4] = (float) (500.0d - qRtx);
        a[5] = (float) (500.0d - qRty);
        a[6] = (float) (500.0d - qRbx);
        a[7] = (float) (qRby + 500.0d);
        if (v >= 0) {
            a[3] = (a[2] * 16.0f) / f3;
            a[5] = (a[4] * 16.0f) / f3;
        } else {
            a[1] = (a[0] * 16.0f) / f3;
            a[7] = (a[6] * 16.0f) / f3;
        }
        return a;
    }

    /** True when both sets agree within 0.001 (the values travel as decimal strings). */
    public static boolean same(float[] a, float[] b) {
        if (a == null || b == null || a.length != 8 || b.length != 8) {
            return false;
        }
        for (int i = 0; i < 8; i++) {
            if (Math.abs(a[i] - b[i]) > 0.001f) {
                return false;
            }
        }
        return true;
    }

    /** Parses the eight mirror strings; null when any is missing or not a number. */
    public static float[] parse(String[] values) {
        if (values == null || values.length != 8) {
            return null;
        }
        float[] out = new float[8];
        for (int i = 0; i < 8; i++) {
            try {
                out[i] = Float.parseFloat(values[i].trim());
            } catch (RuntimeException e) {
                return null;
            }
        }
        return out;
    }
}
