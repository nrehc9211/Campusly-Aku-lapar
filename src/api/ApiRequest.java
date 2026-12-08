package api;

import exception.InvalidInputException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import model.User;

/**
 * One request from the web page. The parameters come from the URL (?a=1&b=2) and from the
 * form body the page sends (same a=1&b=2 format). They are stored in two parallel arrays
 * (keys[] and values[]) with a counter - no HashMap.
 */
public class ApiRequest {
    private static final int MAX_PARAMS = 64;

    private final String method;
    private final String[] keys = new String[MAX_PARAMS];
    private final String[] values = new String[MAX_PARAMS];
    private int count = 0;
    private User user;                 // set by the server from the session cookie (null = not logged in)
    private String newSessionToken;    // set by AuthApi after login / sign-up
    private boolean logout;
    private boolean local;             // true = typed on this computer (localhost), not through a public link

    public ApiRequest(String method, String query, String body) {
        this.method = method;
        parse(query);
        parse(body);
    }

    /** Splits a=1&b=2 into the two parallel arrays. */
    private void parse(String s) {
        if (s == null || s.isEmpty()) {
            return;
        }
        String[] parts = s.split("&");
        for (int i = 0; i < parts.length && count < MAX_PARAMS; i++) {
            int eq = parts[i].indexOf('=');
            String k = eq < 0 ? parts[i] : parts[i].substring(0, eq);
            String v = eq < 0 ? "" : parts[i].substring(eq + 1);
            keys[count] = URLDecoder.decode(k, StandardCharsets.UTF_8);
            values[count] = URLDecoder.decode(v, StandardCharsets.UTF_8);
            count++;
        }
    }

    /** The value of a parameter, or "" if it was not sent. */
    public String get(String key) {
        for (int i = 0; i < count; i++) {
            if (keys[i].equals(key)) {
                return values[i];
            }
        }
        return "";
    }

    /** A parameter as a whole number, or InvalidInputException. */
    public int getInt(String key, String label) throws InvalidInputException {
        try {
            return Integer.parseInt(get(key).trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a whole number.");
        }
    }

    /** A parameter as a number, or InvalidInputException. */
    public double getDouble(String key, String label) throws InvalidInputException {
        try {
            return Double.parseDouble(get(key).trim());
        } catch (NumberFormatException e) {
            throw new InvalidInputException(label + " must be a number, e.g. 25 or 12.50.");
        }
    }

    public boolean isPost() {
        return method.equals("POST");
    }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getNewSessionToken() { return newSessionToken; }
    public void setNewSessionToken(String t) { this.newSessionToken = t; }
    public boolean isLocal() { return local; }
    public void setLocal(boolean local) { this.local = local; }
    public boolean isLogout() { return logout; }
    public void setLogout(boolean logout) { this.logout = logout; }
}
