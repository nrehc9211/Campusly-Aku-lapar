package util;

/**
 * Builds and reads JSON text with plain String methods (indexOf, charAt),
 * because we are not allowed to use an external JSON library.
 * Used by AIHelper now, and by the web server later.
 */
public class JsonUtil {

    /** Escapes text so it can sit inside "double quotes" in JSON. */
    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"') {
                sb.append("\\\"");
            } else if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '\n') {
                sb.append("\\n");
            } else if (c == '\r') {
                sb.append("\\r");
            } else if (c == '\t') {
                sb.append("\\t");
            } else if (c < 0x20) {
                sb.append(String.format("\\u%04x", (int) c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** "abc" -> "\"abc\"" with escaping. */
    public static String quote(String s) {
        return "\"" + escape(s) + "\"";
    }

    /**
     * Finds the first  "key": "value"  in the JSON text and returns value
     * (with escapes like \n and \" turned back into real characters).
     * Returns null if the key is not found.
     */
    public static String extractString(String json, String key) {
        if (json == null) {
            return null;
        }
        String pattern = "\"" + key + "\"";
        int pos = json.indexOf(pattern);
        while (pos >= 0) {
            int i = pos + pattern.length();
            while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
                i++;
            }
            if (i < json.length() && json.charAt(i) == ':') {
                i++;
                while (i < json.length() && Character.isWhitespace(json.charAt(i))) {
                    i++;
                }
                if (i < json.length() && json.charAt(i) == '"') {
                    return readString(json, i + 1);
                }
            }
            pos = json.indexOf(pattern, pos + 1);   // that was not a key, keep looking
        }
        return null;
    }

    /** Reads characters from 'start' until the closing quote. */
    private static String readString(String json, int start) {
        StringBuilder sb = new StringBuilder();
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\\' && i + 1 < json.length()) {
                i++;
                char n = json.charAt(i);
                switch (n) {
                    case 'n':
                        sb.append('\n');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 'b':
                    case 'f':
                        break;
                    case 'u':
                        if (i + 4 < json.length()) {
                            sb.append((char) Integer.parseInt(json.substring(i + 1, i + 5), 16));
                            i += 4;
                        }
                        break;
                    default:
                        sb.append(n);              // \" \\ \/
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
