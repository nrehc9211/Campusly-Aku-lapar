package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import util.FileManager;

/**
 * The ILMU API key each user entered on the website (parallel arrays + counter).
 * Every key is kept in config.txt and read from there (one line per user: USER_KEY_U0001=sk-...),
 * next to the shared API_KEY. config.txt is git-ignored and must never be submitted.
 * A key is used only by Java. The page only ever sees its last 4 characters.
 */
public class ApiKeyManager {
    private static final int MAX_KEYS = 200;

    private String[] userIds = new String[MAX_KEYS];
    private String[] keys = new String[MAX_KEYS];
    private int keyCount = 0;

    private static final String PREFIX = "USER_KEY_";

    /** Reads the USER_KEY_ lines of config.txt. */
    public void load() {
        keyCount = 0;
        String[] lines = FileManager.readLines(FileManager.CONFIG_FILE);
        for (int i = 0; i < lines.length && keyCount < MAX_KEYS; i++) {
            int eq = lines[i].indexOf('=');
            if (lines[i].startsWith(PREFIX) && eq > PREFIX.length() && eq < lines[i].length() - 1) {
                userIds[keyCount] = lines[i].substring(PREFIX.length(), eq).trim();
                keys[keyCount] = lines[i].substring(eq + 1).trim();
                keyCount++;
            }
        }
    }

    /** Writes config.txt again: every other line stays as it is, the key lines come last.
     *  Kept exception-free on save failure (printed) so key saving stays usable. */
    private void save() {
        String[] old = FileManager.readAllLines(FileManager.CONFIG_FILE);
        String[] lines = new String[old.length + keyCount];
        int n = 0;
        for (int i = 0; i < old.length; i++) {
            if (!old[i].startsWith(PREFIX)) {
                lines[n] = old[i];
                n++;
            }
        }
        for (int i = 0; i < keyCount; i++) {
            lines[n] = PREFIX + userIds[i] + "=" + keys[i];
            n++;
        }
        try {
            FileManager.writeLines(FileManager.CONFIG_FILE, lines, n);
        } catch (exception.SaveFailedException e) {
            System.out.println("[ApiKeyManager] " + e.getMessage());
        }
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String userId) {
        for (int i = 0; i < keyCount; i++) {
            if (userIds[i].equals(userId)) {
                return i;
            }
        }
        return -1;
    }

    /** Checks the format: starts with sk-, 12-200 letters, digits, '-', '_' or '.'. Returns the trimmed key. */
    public static String checkFormat(String key) throws InvalidInputException {
        String k = key == null ? "" : key.trim();
        boolean ok = k.startsWith("sk-") && k.length() >= 12 && k.length() <= 200;
        for (int i = 0; i < k.length() && ok; i++) {
            char c = k.charAt(i);
            ok = c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '-' || c == '_' || c == '.';
        }
        if (!ok) {
            throw new InvalidInputException("An ILMU API key starts with sk- and has no spaces. Please copy it again.");
        }
        return k;
    }

    /** Saves or replaces this user's key. */
    public void set(String userId, String key) throws InvalidInputException, ArrayFullException {
        String k = checkFormat(key);
        int idx = indexOf(userId);
        if (idx == -1) {
            if (keyCount == MAX_KEYS) {
                throw new ArrayFullException("No more API keys can be saved (max " + MAX_KEYS + ").");
            }
            idx = keyCount;
            userIds[idx] = userId;
            keyCount++;
        }
        keys[idx] = k;
        save();
    }

    /** This user's key, or null. */
    public String get(String userId) {
        int idx = indexOf(userId);
        return idx == -1 ? null : keys[idx];
    }

    /** What the page may show: the last 4 characters, or "" if there is no key. */
    public String getLast4(String userId) {
        String k = get(userId);
        return k == null ? "" : k.substring(k.length() - 4);
    }

    /** Removes the key (shift left). */
    public void remove(String userId) {
        int idx = indexOf(userId);
        if (idx == -1) {
            return;
        }
        for (int i = idx; i < keyCount - 1; i++) {
            userIds[i] = userIds[i + 1];
            keys[i] = keys[i + 1];
        }
        keyCount--;
        userIds[keyCount] = null;
        keys[keyCount] = null;
        save();
    }
}
