package io.github.sevenleo.keystoneprofiles.profile;

import java.util.ArrayList;
import java.util.List;

/**
 * JSON (de)serialization for profiles. No Android imports.
 * Accepts: a single object, a bare array, or the envelope
 * {"format":"tcorrection-mod-profiles","version":1,"profiles":[...]}.
 */
public final class ProfileJson {
    // Kept from the old project name so files exported by earlier builds still import.
    private static final String FORMAT = "tcorrection-mod-profiles";
    private static final int VERSION = 1;

    private ProfileJson() { }

    public static String encode(Profile p) {
        java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("name", p.name == null ? "" : p.name);
        m.put("corners", toList(p.corners));
        m.put("zoom", p.zoom);
        m.put("rotation", p.rotation);
        m.put("horizontal", p.horizontal);
        m.put("vertical", p.vertical);
        m.put("autoKeystone", p.autoKeystone);
        return Json.encode(m);
    }

    public static String encodeAll(List<Profile> profiles) {
        java.util.LinkedHashMap<String, Object> env = new java.util.LinkedHashMap<>();
        env.put("format", FORMAT);
        env.put("version", VERSION);
        List<Object> arr = new ArrayList<>();
        List<Profile> profList = profiles == null ? new ArrayList<Profile>() : profiles;
        for (Profile p : profList) {
            arr.add(toMap(p));
        }
        env.put("profiles", arr);
        return Json.encode(env);
    }

    public static Profile decode(String json) {
        Object v = Json.parse(json);
        return toProfile(v);
    }

    public static List<Profile> decodeAll(String json) {
        Object v = Json.parse(json);
        List<Profile> out = new ArrayList<>();
        if (v instanceof java.util.Map) {
            @SuppressWarnings("unchecked")
            java.util.Map<String, Object> m = (java.util.Map<String, Object>) v;
            Object fmt = m.get("format");
            if (FORMAT.equals(fmt)) {
                Object profiles = m.get("profiles");
                if (profiles instanceof java.util.List) {
                    for (Object item : (java.util.List<Object>) profiles) {
                        out.add(toProfile(item));
                    }
                }
                return out;
            }
            // single object
            out.add(toProfile(m));
            return out;
        }
        if (v instanceof java.util.List) {
            for (Object item : (java.util.List<Object>) v) {
                out.add(toProfile(item));
            }
            return out;
        }
        throw new IllegalArgumentException("expected profile object or array");
    }

    /** Parses an import file and rejects it whole if any profile is outside the allowed limits. */
    public static List<Profile> decodeImport(String json) {
        List<Profile> list = decodeAll(json);
        for (Profile p : list) {
            String err = p.validate();
            if (err != null) {
                throw new IllegalArgumentException("profile \"" + p.name + "\": " + err);
            }
        }
        return list;
    }

    public static List<Profile> importMerge(List<Profile> existing, List<Profile> incoming) {
        List<Profile> merged = new ArrayList<>();
        if (existing != null) merged.addAll(existing);
        if (incoming == null) return merged;
        for (Profile p : incoming) {
            String base = p.name == null || p.name.isEmpty() ? "Unnamed" : p.name;
            String name = base;
            int n = 2;
            while (nameTaken(merged, name)) {
                name = base + " (" + n + ")";
                n++;
            }
            Profile copy = p.copy();
            copy.name = name;
            merged.add(copy);
        }
        return merged;
    }

    private static boolean nameTaken(List<Profile> list, String name) {
        for (Profile p : list) {
            String n = p.name == null ? "" : p.name;
            if (n.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static Profile toProfile(Object v) {
        if (!(v instanceof java.util.Map)) {
            throw new IllegalArgumentException("profile must be an object");
        }
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> m = (java.util.Map<String, Object>) v;
        Profile p = new Profile();
        Object nm = m.get("name");
        p.name = nm == null ? "Unnamed" : String.valueOf(nm);
        if (p.name.isEmpty()) {
            p.name = "Unnamed";
        }
        Object corners = m.get("corners");
        if (corners instanceof java.util.List) {
            java.util.List<?> list = (java.util.List<?>) corners;
            if (list.size() != 8) {
                throw new IllegalArgumentException("corners must have exactly 8 entries");
            }
            int[] c = new int[8];
            for (int i = 0; i < 8; i++) {
                c[i] = toInt(list.get(i));
            }
            p.corners = c;
        } else {
            throw new IllegalArgumentException("corners missing");
        }
        p.zoom = toIntOrDefault(m.get("zoom"), 100);
        p.rotation = toIntOrDefault(m.get("rotation"), 0);
        p.horizontal = toIntOrDefault(m.get("horizontal"), 0);
        p.vertical = toIntOrDefault(m.get("vertical"), 0);
        p.autoKeystone = toBoolOrDefault(m.get("autoKeystone"), false);
        return p;
    }

    private static int toInt(Object v) {
        if (v instanceof Number) {
            double d = ((Number) v).doubleValue();
            if (d != Math.floor(d)) {
                throw new IllegalArgumentException("non-integral number " + v);
            }
            return (int) d;
        }
        if (v instanceof String) {
            return Integer.parseInt(((String) v).trim());
        }
        throw new IllegalArgumentException("expected number, got " + v);
    }

    private static int toIntOrDefault(Object v, int def) {
        if (v == null) return def;
        return toInt(v);
    }

    private static boolean toBoolOrDefault(Object v, boolean def) {
        if (v == null) return def;
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        return Boolean.parseBoolean(String.valueOf(v));
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<String, Object> toMap(Profile p) {
        java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("name", p.name == null ? "" : p.name);
        m.put("corners", toList(p.corners));
        m.put("zoom", p.zoom);
        m.put("rotation", p.rotation);
        m.put("horizontal", p.horizontal);
        m.put("vertical", p.vertical);
        m.put("autoKeystone", p.autoKeystone);
        return m;
    }

    private static List<Object> toList(int[] arr) {
        List<Object> list = new ArrayList<>();
        for (int v : arr) {
            list.add(v);
        }
        return list;
    }
}
