package lms.web;

/** Tiny JSON writer so the project needs no external libraries. */
final class Json {
    private Json() {}

    static String quote(String s) {
        if (s == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    static class Obj {
        private final StringBuilder sb = new StringBuilder("{");
        private boolean first = true;

        private Obj key(String k) {
            if (!first) sb.append(',');
            first = false;
            sb.append(quote(k)).append(':');
            return this;
        }

        Obj put(String k, String v) { key(k).sb.append(quote(v)); return this; }
        Obj put(String k, long v) { key(k).sb.append(v); return this; }
        Obj put(String k, double v) { key(k).sb.append(String.format("%.2f", v)); return this; }
        Obj put(String k, boolean v) { key(k).sb.append(v); return this; }
        Obj putRaw(String k, Object json) { key(k).sb.append(json); return this; }

        @Override public String toString() { return sb + "}"; }
    }

    static class Arr {
        private final StringBuilder sb = new StringBuilder("[");
        private boolean first = true;

        Arr add(Object rawJson) {
            if (!first) sb.append(',');
            first = false;
            sb.append(rawJson);
            return this;
        }

        Arr addString(String s) { return add(quote(s)); }

        @Override public String toString() { return sb + "]"; }
    }
}
