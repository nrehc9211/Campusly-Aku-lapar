package api;

import java.security.SecureRandom;

/**
 * Remembers who is logged in. After login the browser gets a random token in a cookie;
 * every later request sends it back and we look up the user ID here.
 * Parallel arrays tokens[] / userIds[] + counter (no HashMap). Not saved to a file:
 * restarting the server logs everyone out.
 */
public class SessionManager {
    private static final int MAX_SESSIONS = 300;

    private final String[] tokens = new String[MAX_SESSIONS];
    private final String[] userIds = new String[MAX_SESSIONS];
    private int count = 0;
    private final SecureRandom random = new SecureRandom();

    /** Creates a new session and returns its token. */
    public String create(String userId) {
        if (count == MAX_SESSIONS) {
            removeAt(0);                                  // drop the oldest session
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            sb.append(Integer.toHexString(random.nextInt(16)));
        }
        tokens[count] = sb.toString();
        userIds[count] = userId;
        count++;
        return tokens[count - 1];
    }

    /** The user ID for this token, or null. */
    public String find(String token) {
        if (token == null) {
            return null;
        }
        for (int i = 0; i < count; i++) {
            if (tokens[i].equals(token)) {
                return userIds[i];
            }
        }
        return null;
    }

    /** Logs this session out. */
    public void remove(String token) {
        for (int i = 0; i < count; i++) {
            if (tokens[i].equals(token)) {
                removeAt(i);
                return;
            }
        }
    }

    /** Deletes one element: the later ones move left and the counter goes down. */
    private void removeAt(int idx) {
        for (int i = idx; i < count - 1; i++) {
            tokens[i] = tokens[i + 1];
            userIds[i] = userIds[i + 1];
        }
        count--;
    }
}
