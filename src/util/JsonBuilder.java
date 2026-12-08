package util;

/**
 * Builds one JSON object as text, e.g.
 *   new JsonBuilder().put("name", "Ali").put("age", 20).toString()
 *   -> {"name":"Ali","age":20}
 * Only String and StringBuilder are used (no JSON library, no Collections).
 */
public class JsonBuilder {
    private final StringBuilder sb = new StringBuilder("{");
    private boolean first = true;

    /** Writes the comma and the name of the next value. */
    private void key(String k) {
        if (!first) {
            sb.append(',');
        }
        first = false;
        sb.append(JsonUtil.quote(k)).append(':');
    }

    /** Adds one value. */
    public JsonBuilder put(String k, String v) {
        key(k);
        sb.append(v == null ? "null" : JsonUtil.quote(v));
        return this;
    }

    /** Adds one value. */
    public JsonBuilder put(String k, int v) {
        key(k);
        sb.append(v);
        return this;
    }

    /** Adds one value. */
    public JsonBuilder put(String k, double v) {
        key(k);
        sb.append(v);
        return this;
    }

    /** Adds one value. */
    public JsonBuilder put(String k, boolean v) {
        key(k);
        sb.append(v);
        return this;
    }

    /** Adds a value that is already JSON (an object or array). */
    public JsonBuilder putRaw(String k, String json) {
        key(k);
        sb.append(json == null ? "null" : json);
        return this;
    }

    /** A JSON array of strings. */
    public JsonBuilder putList(String k, String[] values) {
        StringBuilder a = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                a.append(',');
            }
            a.append(JsonUtil.quote(values[i]));
        }
        return putRaw(k, a.append(']').toString());
    }

    @Override
    public String toString() {
        return sb.toString() + "}";
    }

    /** Joins the first 'count' JSON items into a JSON array. */
    public static String array(String[] items, int count) {
        StringBuilder a = new StringBuilder("[");
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                a.append(',');
            }
            a.append(items[i]);
        }
        return a.append(']').toString();
    }
}
