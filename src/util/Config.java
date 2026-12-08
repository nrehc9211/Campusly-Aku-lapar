package util;

/**
 * Reads config.txt (KEY=value lines) into two parallel arrays.
 * config.txt holds the API key, so it is never uploaded to GitHub.
 */
public class Config {
    private final String[] keys = new String[300];
    private final String[] values = new String[300];
    private int count = 0;

    public Config(String path) {
        String[] lines = FileManager.readLines(path);
        for (int i = 0; i < lines.length; i++) {
            int eq = lines[i].indexOf('=');
            if (eq <= 0 || count == keys.length) {
                continue;
            }
            keys[count] = lines[i].substring(0, eq).trim();
            values[count] = lines[i].substring(eq + 1).trim();
            count++;
        }
    }

    /** Returns the value for the key, or defaultValue if missing or empty.
     *  An environment variable with the same name wins over config.txt (used when deployed online,
     *  e.g. API_KEY set in Railway's Variables, so the key is never in a file). */
    public String get(String key, String defaultValue) {
        String env = System.getenv(key);
        if (env != null && !env.trim().isEmpty()) {
            return env.trim();
        }
        for (int i = 0; i < count; i++) {
            if (keys[i].equals(key) && !values[i].isEmpty()) {
                return values[i];
            }
        }
        return defaultValue;
    }

    /** A setting as a whole number, or the default. */
    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
