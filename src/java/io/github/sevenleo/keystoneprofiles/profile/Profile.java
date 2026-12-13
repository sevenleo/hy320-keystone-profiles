package io.github.sevenleo.keystoneprofiles.profile;

import java.util.Arrays;

/**
 * One saved configuration profile: profile name, 8 keystone corners, zoom,
 * rotation, horizontal/vertical keystone and auto-keystone state.
 * No Android imports (pure Java, JVM-testable).
 */
public class Profile {
    public String name;
    public int[] corners = new int[8]; // index 0..7 -> persist.cus.keystone.lbx..rty
    public int zoom = 100;
    public int rotation;
    public int horizontal;
    public int vertical;
    public boolean autoKeystone;

    public Profile() { }

    public Profile(String name, int[] corners, int zoom, int rotation, int horizontal, int vertical, boolean autoKeystone) {
        this.name = name;
        this.corners = corners == null ? new int[8] : corners.clone();
        this.zoom = zoom;
        this.rotation = rotation;
        this.horizontal = horizontal;
        this.vertical = vertical;
        this.autoKeystone = autoKeystone;
    }

    /**
     * Checks the values against the limits the original app's own screens can produce
     * (ZoomActivity, ManuelCorrectionActivity, AngleActivity); SetTrapezoid itself validates
     * nothing. Returns null when valid, otherwise the first problem found.
     */
    public String validate() {
        if (corners == null || corners.length != 8) {
            return "corners must have exactly 8 entries";
        }
        for (int i = 0; i < 8; i++) {
            if (corners[i] < 0 || corners[i] > 210 || corners[i] % 3 != 0) {
                return "corner " + i + " = " + corners[i] + " (allowed 0..210 in steps of 3)";
            }
        }
        if (zoom < 50 || zoom > 100) {
            return "zoom = " + zoom + " (allowed 50..100)";
        }
        if (rotation != 0) {
            return "rotation = " + rotation + " (only 0 is allowed)";
        }
        if (horizontal < -40 || horizontal > 40) {
            return "horizontal = " + horizontal + " (allowed -40..40)";
        }
        if (vertical < -40 || vertical > 40) {
            return "vertical = " + vertical + " (allowed -40..40)";
        }
        return null;
    }

    /**
     * Two key presses in the original Zoom screen that re-apply the full geometry and leave the
     * zoom unchanged. Down does nothing at zoom 50, so that case starts with Up.
     */
    public String reapplyKeys() {
        return zoom <= 50 ? "Up, then Down" : "Down, then Up";
    }

    public Profile copy() {
        return new Profile(name, corners, zoom, rotation, horizontal, vertical, autoKeystone);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Profile)) return false;
        Profile p = (Profile) o;
        return zoom == p.zoom && rotation == p.rotation && horizontal == p.horizontal
                && vertical == p.vertical && autoKeystone == p.autoKeystone
                && java.util.Objects.equals(name, p.name)
                && Arrays.equals(corners, p.corners);
    }

    @Override
    public int hashCode() {
        int h = java.util.Objects.hash(name, zoom, rotation, horizontal, vertical, autoKeystone);
        return 31 * h + Arrays.hashCode(corners);
    }

    @Override
    public String toString() {
        return name + " (zoom=" + zoom + ", rot=" + rotation + ", h=" + horizontal
                + ", v=" + vertical + ", auto=" + autoKeystone + ")";
    }
}
