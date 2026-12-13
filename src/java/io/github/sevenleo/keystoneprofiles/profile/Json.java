package io.github.sevenleo.keystoneprofiles.profile;

/**
 * Minimal JSON writer/parser with zero dependencies (no org.json), so it is
 * testable on a plain JVM. Supports objects, arrays, strings, numbers (integral
 * and decimal), booleans and null. Escapes quotes, backslashes and control chars.
 */
public final class Json {
    private Json() { }

    /** Encode a string as a JSON string literal. */
    public static String quote(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder b = new StringBuilder();
        b.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\b': b.append("\\b"); break;
                case '\f': b.append("\\f"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        b.append('"');
        return b.toString();
    }

    public static String encodeNumber(Number n) {
        if (n == null) {
            return "null";
        }
        String s = n.toString();
        // force a decimal point so integers stay integers when re-parsed as Double
        if (!s.contains(".") && !s.toLowerCase().contains("e")) {
            s = s + ".0";
        }
        return s;
    }

    public static String encode(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof String) {
            return quote((String) value);
        }
        if (value instanceof Number) {
            return encodeNumber((Number) value);
        }
        if (value instanceof Boolean) {
            return value.toString();
        }
        if (value instanceof java.util.Map) {
            return encodeMap((java.util.Map<?, ?>) value);
        }
        if (value.getClass().isArray()) {
            return encodeArray(java.util.Arrays.asList((Object[]) value));
        }
        if (value instanceof java.util.List) {
            return encodeArray((java.util.List<?>) value);
        }
        return quote(String.valueOf(value));
    }

    private static String encodeMap(java.util.Map<?, ?> m) {
        StringBuilder b = new StringBuilder();
        b.append('{');
        boolean first = true;
        for (java.util.Map.Entry<?, ?> e : m.entrySet()) {
            if (!first) b.append(',');
            first = false;
            b.append(quote(String.valueOf(e.getKey())));
            b.append(':');
            b.append(encode(e.getValue()));
        }
        b.append('}');
        return b.toString();
    }

    private static String encodeArray(java.util.List<?> list) {
        StringBuilder b = new StringBuilder();
        b.append('[');
        boolean first = true;
        for (Object item : list) {
            if (!first) b.append(',');
            first = false;
            b.append(encode(item));
        }
        b.append(']');
        return b.toString();
    }

    /** Parse JSON into Map/List/String/Double/Boolean/null. Throws IllegalArgumentException on malformed input. */
    @SuppressWarnings("unchecked")
    public static Object parse(String s) {
        if (s == null) {
            throw new IllegalArgumentException("null input");
        }
        Parser p = new Parser(s);
        Object v = p.parseValue();
        p.skipWs();
        if (p.pos < p.s.length()) {
            throw new IllegalArgumentException("trailing data at pos " + p.pos);
        }
        return v;
    }

    private static class Parser {
        final String s;
        int pos;

        Parser(String s) {
            this.s = s;
        }

        void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        char peek() {
            return s.charAt(pos);
        }

        char next() {
            return s.charAt(pos++);
        }

        Object parseValue() {
            skipWs();
            if (pos >= s.length()) {
                throw new IllegalArgumentException("unexpected end of input");
            }
            char c = peek();
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't' || c == 'f') return parseBool();
            if (c == 'n') return parseNull();
            return parseNumber();
        }

        java.util.Map<String, Object> parseObject() {
            java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>();
            pos++; // {
            skipWs();
            if (peek() == '}') { pos++; return m; }
            while (true) {
                skipWs();
                if (peek() != '"') {
                    throw new IllegalArgumentException("expected string key at pos " + pos);
                }
                String key = parseString();
                skipWs();
                if (peek() != ':') {
                    throw new IllegalArgumentException("expected ':' after key at pos " + pos);
                }
                pos++; // :
                m.put(key, parseValue());
                skipWs();
                char c = peek();
                if (c == ',') { pos++; continue; }
                if (c == '}') { pos++; return m; }
                throw new IllegalArgumentException("expected ',' or '}' at pos " + pos);
            }
        }

        java.util.List<Object> parseArray() {
            java.util.ArrayList<Object> list = new java.util.ArrayList<>();
            pos++; // [
            skipWs();
            if (peek() == ']') { pos++; return list; }
            while (true) {
                list.add(parseValue());
                skipWs();
                char c = peek();
                if (c == ',') { pos++; continue; }
                if (c == ']') { pos++; return list; }
                throw new IllegalArgumentException("expected ',' or ']' at pos " + pos);
            }
        }

        String parseString() {
            pos++; // opening "
            StringBuilder b = new StringBuilder();
            while (true) {
                if (pos >= s.length()) {
                    throw new IllegalArgumentException("unterminated string");
                }
                char c = next();
                if (c == '"') {
                    return b.toString();
                }
                if (c == '\\') {
                    if (pos >= s.length()) {
                        throw new IllegalArgumentException("unterminated escape");
                    }
                    char e = next();
                    switch (e) {
                        case '"': b.append('"'); break;
                        case '\\': b.append('\\'); break;
                        case '/': b.append('/'); break;
                        case 'b': b.append('\b'); break;
                        case 'f': b.append('\f'); break;
                        case 'n': b.append('\n'); break;
                        case 'r': b.append('\r'); break;
                        case 't': b.append('\t'); break;
                        case 'u':
                            if (pos + 4 > s.length()) {
                                throw new IllegalArgumentException("bad \\u escape");
                            }
                            String hex = s.substring(pos, pos + 4);
                            pos += 4;
                            int cp;
                            try {
                                cp = Integer.parseInt(hex, 16);
                            } catch (NumberFormatException ex) {
                                throw new IllegalArgumentException("bad \\u escape");
                            }
                            b.append((char) cp);
                            break;
                        default:
                            throw new IllegalArgumentException("bad escape \\" + e);
                    }
                } else {
                    b.append(c);
                }
            }
        }

        Boolean parseBool() {
            if (s.startsWith("true", pos)) {
                pos += 4;
                return true;
            }
            if (s.startsWith("false", pos)) {
                pos += 5;
                return false;
            }
            throw new IllegalArgumentException("invalid literal at pos " + pos);
        }

        Object parseNull() {
            if (s.startsWith("null", pos)) {
                pos += 4;
                return null;
            }
            throw new IllegalArgumentException("invalid literal at pos " + pos);
        }

        Object parseNumber() {
            int start = pos;
            if (peek() == '-') pos++;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.' || s.charAt(pos) == 'e' || s.charAt(pos) == 'E' || s.charAt(pos) == '+' || s.charAt(pos) == '-')) {
                pos++;
            }
            String num = s.substring(start, pos);
            try {
                return Double.parseDouble(num);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("invalid number " + num);
            }
        }
    }
}
