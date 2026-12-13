package io.github.sevenleo.keystoneprofiles.profile;

/**
 * Pure-JVM test for Json + Profile + ProfileJson + importMerge.
 * Run: javac -d out Json.java Profile.java ProfileJson.java JsonProfileTest.java && java JsonProfileTest
 */
public class JsonProfileTest {
    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) {
        check("round-trip envelope", testRoundTripEnvelope());
        check("bare array accepted", testBareArray());
        check("single object accepted", testSingleObject());
        check("malformed rejected", testMalformedRejected());
        check("corners length != 8 rejected", testCornersLength());
        check("non-integral 1.5 rejected", testNonIntegral());
        check("name escaping", testNameEscaping());
        check("importMerge duplicate rename", testImportMerge());
        check("live-like profile valid", testValidProfile());
        check("out-of-range values rejected", testOutOfRangeRejected());
        check("import rejected whole on one bad profile", testImportRejectsBad());
        check("reapply key order", testReapplyKeys());
        check("geometry matches device (2026-12 image)", testGeometryCurrent());
        check("geometry matches device (2026-11 image)", testGeometryOld());
        check("geometry detects a different image", testGeometryDiffers());
        check("mirror parsing", testParse());

        System.out.println((failed == 0 ? "ALL TESTS PASSED" : (failed + " TEST(S) FAILED")));
        if (failed > 0) System.exit(1);
    }

    static void check(String name, boolean ok) {
        if (ok) {
            System.out.println("PASS " + name);
            passed++;
        } else {
            System.out.println("FAIL " + name);
            failed++;
        }
    }

    // ---------- tests ----------
    static boolean testRoundTripEnvelope() {
        Profile a = new Profile("Alpha", new int[]{1,2,3,4,5,6,7,8}, 75, 5, -2, 3, true);
        Profile b = new Profile("Beta", new int[]{0,0,0,0,0,0,0,0}, 100, 0, 0, 0, false);
        java.util.List<Profile> list = new java.util.ArrayList<>();
        list.add(a);
        list.add(b);
        String json = ProfileJson.encodeAll(list);
        java.util.List<Profile> back = ProfileJson.decodeAll(json);
        if (back.size() != 2) return false;
        if (!back.get(0).equals(a)) return false;
        if (!back.get(1).equals(b)) return false;
        return true;
    }

    static boolean testBareArray() {
        String json = "[{\"name\":\"X\",\"corners\":[0,0,0,0,0,0,0,0],\"zoom\":50,\"rotation\":0,\"horizontal\":0,\"vertical\":0,\"autoKeystone\":false}]";
        java.util.List<Profile> back = ProfileJson.decodeAll(json);
        return back.size() == 1 && "X".equals(back.get(0).name) && back.get(0).zoom == 50;
    }

    static boolean testSingleObject() {
        String json = "{\"name\":\"Solo\",\"corners\":[9,9,9,9,9,9,9,9],\"zoom\":60,\"rotation\":1,\"horizontal\":2,\"vertical\":3,\"autoKeystone\":true}";
        java.util.List<Profile> back = ProfileJson.decodeAll(json);
        return back.size() == 1 && "Solo".equals(back.get(0).name) && back.get(0).autoKeystone;
    }

    static boolean testMalformedRejected() {
        try {
            ProfileJson.decodeAll("{not json");
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    static boolean testCornersLength() {
        try {
            ProfileJson.decodeAll("{\"name\":\"Bad\",\"corners\":[1,2,3],\"zoom\":100,\"rotation\":0,\"horizontal\":0,\"vertical\":0,\"autoKeystone\":false}");
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    static boolean testNonIntegral() {
        try {
            ProfileJson.decodeAll("{\"name\":\"Bad\",\"corners\":[1,2,3,4,5,6,7,8],\"zoom\":1.5,\"rotation\":0,\"horizontal\":0,\"vertical\":0,\"autoKeystone\":false}");
            return false;
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    static boolean testNameEscaping() {
        String name = "line1\"line2\\line3\nline4\tcaf\u00e9";
        Profile p = new Profile(name, new int[]{0,0,0,0,0,0,0,0}, 100, 0, 0, 0, false);
        String json = ProfileJson.encode(p);
        Profile back = ProfileJson.decode(json);
        return back.name.equals(name);
    }

    static boolean testImportMerge() {
        java.util.List<Profile> existing = new java.util.ArrayList<>();
        existing.add(new Profile("A", new int[8], 100, 0, 0, 0, false));
        java.util.List<Profile> incoming = new java.util.ArrayList<>();
        incoming.add(new Profile("A", new int[8], 50, 0, 0, 0, false));
        incoming.add(new Profile("A", new int[8], 60, 0, 0, 0, false));
        java.util.List<Profile> merged = ProfileJson.importMerge(existing, incoming);
        if (merged.size() != 3) return false;
        if (!"A".equals(merged.get(0).name)) return false;
        if (!"A (2)".equals(merged.get(1).name)) return false;
        if (!"A (3)".equals(merged.get(2).name)) return false;
        return true;
    }

    static Profile live() {
        // values recorded on the device: lty=27, rby=60, rty=33, h=24, v=3
        return new Profile("Live", new int[]{0, 0, 0, 27, 0, 60, 0, 33}, 100, 0, 24, 3, false);
    }

    static boolean testValidProfile() {
        Profile p = live();
        if (p.validate() != null) return false;
        p.zoom = 50; p.horizontal = -40; p.vertical = 40; p.corners[0] = 210;
        return p.validate() == null;
    }

    static boolean testOutOfRangeRejected() {
        int[][] zooms = {{0}, {49}, {101}};
        for (int[] z : zooms) { Profile p = live(); p.zoom = z[0]; if (p.validate() == null) return false; }
        int[] badCorners = {-3, 1, 211, 213, 1000};
        for (int c : badCorners) { Profile p = live(); p.corners[2] = c; if (p.validate() == null) return false; }
        Profile r = live(); r.rotation = 5; if (r.validate() == null) return false;
        Profile h = live(); h.horizontal = 41; if (h.validate() == null) return false;
        Profile v = live(); v.vertical = -41; if (v.validate() == null) return false;
        Profile n = live(); n.corners = new int[3]; if (n.validate() == null) return false;
        return true;
    }

    static boolean testImportRejectsBad() {
        String good = "{\"name\":\"Good\",\"corners\":[0,0,0,27,0,60,0,33],\"zoom\":100,\"rotation\":0,\"horizontal\":24,\"vertical\":3}";
        String bad = "{\"name\":\"Bad\",\"corners\":[0,0,0,0,0,0,0,0],\"zoom\":0,\"rotation\":0,\"horizontal\":0,\"vertical\":0}";
        if (ProfileJson.decodeImport("[" + good + "]").size() != 1) return false;
        try {
            ProfileJson.decodeImport("[" + good + "," + bad + "]");
            return false;
        } catch (IllegalArgumentException e) {
            return e.getMessage().contains("Bad");
        }
    }

    static boolean testReapplyKeys() {
        Profile p = live();
        if (!"Down, then Up".equals(p.reapplyKeys())) return false;
        p.zoom = 50;
        return "Up, then Down".equals(p.reapplyKeys());
    }

    // Mirrors read from the device after the original app applied each source set.
    static boolean testGeometryCurrent() {
        Profile p = new Profile("Now", new int[]{0, 0, 6, 27, 18, 60, 42, 18}, 80, 0, 16, 3, false);
        float[] want = {164.0f, 164.0f, 173.23062f, 229.82503f, 139.33783f, 184.85947f, 114.4f, 148.0f};
        return java.util.Arrays.equals(Geometry.mirrors(p, false), want);
    }

    static boolean testGeometryOld() {
        Profile p = new Profile("Nov", new int[]{0, 0, 0, 27, 0, 60, 0, 33}, 100, 0, 24, 3, false);
        float[] want = {120.0f, 120.0f, 126.954f, 225.696f, 9.15f, 16.266666f, 0.0f, 60.0f};
        return java.util.Arrays.equals(Geometry.mirrors(p, false), want);
    }

    static boolean testGeometryDiffers() {
        Profile now = new Profile("Now", new int[]{0, 0, 6, 27, 18, 60, 42, 18}, 80, 0, 16, 3, false);
        float[] oldImage = {120.0f, 120.0f, 126.954f, 225.696f, 9.15f, 16.266666f, 0.0f, 60.0f};
        return !Geometry.same(Geometry.mirrors(now, false), oldImage)
                && Geometry.same(Geometry.mirrors(now, false), Geometry.mirrors(now.copy(), false));
    }

    static boolean testParse() {
        float[] f = Geometry.parse(new String[]{"120.0", "120.0", "126.954", "225.696", "9.15", "16.266666", "0.0", "60.0"});
        if (f == null || f[3] != 225.696f) return false;
        if (Geometry.parse(new String[]{"", "1", "1", "1", "1", "1", "1", "1"}) != null) return false;
        return Geometry.parse(new String[]{"1"}) == null;
    }
}
