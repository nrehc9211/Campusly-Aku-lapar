package app;

import api.AdminApi;
import api.ApiHandler;
import api.ApiRequest;
import api.AuthApi;
import api.HomeApi;
import api.PostApi;
import api.SessionManager;
import api.StudyApi;
import api.TeamApi;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import exception.CampuslyException;
import exception.NotFoundException;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import model.User;
import util.JsonBuilder;

/**
 * The bridge between the web page and the Java backend.
 * Uses only the JDK's built-in com.sun.net.httpserver (no frameworks).
 *   /api/<group>/<action>  -> the ApiHandler registered for that group (returns JSON)
 *   /uploads/<file>        -> a photo from the uploads folder
 *   anything else          -> a file from the web folder (index.html, app.css, app.js)
 * The browser keeps a "session" cookie; we use it to find out who is logged in.
 */
public class HttpApiServer {
    private static final int MAX_BODY = 9 * 1024 * 1024;   // photos are sent inside the form

    private final ServiceHub hub;
    private final SessionManager sessions = new SessionManager();
    private final String[] groups = new String[16];            // parallel arrays: group name -> handler
    private final ApiHandler[] handlers = new ApiHandler[16];
    private int handlerCount = 0;

    public HttpApiServer(ServiceHub hub) {
        this.hub = hub;
        AuthApi auth = new AuthApi(hub, sessions);
        register("auth", auth);
        register("profile", auth);
        TeamApi teams = new TeamApi(hub);
        register("teams", teams);
        register("events", teams);
        register("lost", new PostApi(hub, "LOSTFOUND"));
        register("market", new PostApi(hub, "SALE"));
        StudyApi study = new StudyApi(hub);
        register("spectrum", study);
        register("calendar", study);
        register("resume", study);
        HomeApi home = new HomeApi(hub);
        register("home", home);
        register("assistant", home);
        register("admin", new AdminApi(hub));
    }

    /** Connects a group name (first part of the address) with its handler. */
    private void register(String group, ApiHandler h) {
        groups[handlerCount] = group;
        handlers[handlerCount] = h;
        handlerCount++;
    }

    /** The handler of a group, or null. */
    private ApiHandler find(String group) {
        for (int i = 0; i < handlerCount; i++) {
            if (groups[i].equals(group)) {
                return handlers[i];
            }
        }
        return null;
    }

    /** Starts the web server. HOST=127.0.0.1 (default) = this computer only; HOST=0.0.0.0 when deployed online. */
    public void start(int port) throws IOException {
        String host = hub.config.get("HOST", "127.0.0.1");
        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/uploads/", ex -> serveFile(ex, new File("uploads"), ex.getRequestURI().getPath().substring("/uploads/".length())));
        server.createContext("/", ex -> {
            String path = ex.getRequestURI().getPath();
            serveFile(ex, new File("web"), path.equals("/") ? "index.html" : path.substring(1));
        });
        server.start();
    }

    // ---------------- API ----------------

    /** One request: finds the user, calls the handler and turns every custom exception into an error message. */
    private void handleApi(HttpExchange ex) throws IOException {
        String json;
        String setCookie = null;
        boolean locked = false;
        try {
            String[] parts = ex.getRequestURI().getPath().split("/");      // "", "api", group, action
            if (parts.length < 4) {
                throw new NotFoundException("Unknown API address.");
            }
            String body = ex.getRequestMethod().equals("POST") ? readBody(ex.getRequestBody()) : "";
            ApiRequest r = new ApiRequest(ex.getRequestMethod(), ex.getRequestURI().getRawQuery(), body);
            r.setLocal(isLocal(ex));
            String token = cookie(ex, "session");
            hub.lock.lock();                    // the text menu may be using the managers
            locked = true;
            String userId = sessions.find(token);
            if (userId != null) {
                try {
                    r.setUser(hub.users.findById(userId));
                } catch (NotFoundException e) {
                    sessions.remove(token);                                  // the account was deleted
                }
            }
            ApiHandler h = find(parts[2]);
            json = h == null ? null : h.handle(parts[3], r);
            if (json == null) {
                throw new NotFoundException("Unknown API address /api/" + parts[2] + "/" + parts[3] + ".");
            }
            if (r.getNewSessionToken() != null) {
                setCookie = "session=" + r.getNewSessionToken() + "; Path=/; HttpOnly; SameSite=Lax";
            }
            if (r.isLogout() && token != null) {
                sessions.remove(token);
                setCookie = "session=; Path=/; Max-Age=0";
            }
        } catch (exception.SaveFailedException e) {
            hub.reloadAll();                    // undo the change in memory: the files were not changed
            json = new JsonBuilder().put("ok", false).put("type", e.getClass().getSimpleName())
                .put("error", e.getMessage() + " Your change was not saved.").toString();
        } catch (CampuslyException e) {
            // every custom exception is caught here and shown on the page
            json = new JsonBuilder().put("ok", false).put("type", e.getClass().getSimpleName())
                .put("error", e.getMessage()).toString();
        } catch (RuntimeException e) {
            json = new JsonBuilder().put("ok", false).put("type", "ServerError")
                .put("error", "Something went wrong on the server: " + e).toString();
            e.printStackTrace();
        } finally {
            if (locked) {
                hub.lock.unlock();
            }
        }
        if (setCookie != null) {
            ex.getResponseHeaders().add("Set-Cookie", setCookie);
        }
        send(ex, 200, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    /** True only for http://localhost on this computer. A tunnel (e.g. Cloudflare) has another host name and adds headers. */
    private static boolean isLocal(HttpExchange ex) {
        String host = ex.getRequestHeaders().getFirst("Host");
        if (host == null || !(host.startsWith("localhost:") || host.startsWith("127.0.0.1:"))) {
            return false;
        }
        String[] proxyHeaders = { "Cf-Connecting-Ip", "Cf-Ray", "Cdn-Loop", "X-Forwarded-For", "X-Forwarded-Host", "X-Forwarded-Proto", "Forwarded" };
        for (int i = 0; i < proxyHeaders.length; i++) {
            if (ex.getRequestHeaders().containsKey(proxyHeaders[i])) {
                return false;
            }
        }
        return ex.getRemoteAddress().getAddress().isLoopbackAddress();
    }

    /** Reads the form data, with a size limit. */
    private static String readBody(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int n;
        while ((n = in.read(chunk)) != -1) {
            buf.write(chunk, 0, n);
            if (buf.size() > MAX_BODY) {
                throw new IOException("Request too large");
            }
        }
        return buf.toString(StandardCharsets.UTF_8);
    }

    /** The value of one cookie, or null. */
    private static String cookie(HttpExchange ex, String name) {
        String all = ex.getRequestHeaders().getFirst("Cookie");
        if (all == null) {
            return null;
        }
        String[] parts = all.split(";");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim();
            if (p.startsWith(name + "=")) {
                return p.substring(name.length() + 1);
            }
        }
        return null;
    }

    // ---------------- static files ----------------

    /** Sends a file of the web page; addresses that leave the folder are refused. */
    private static void serveFile(HttpExchange ex, File root, String relative) throws IOException {
        if (relative.contains("..") || relative.contains("\\")) {               // no escaping the folder
            send(ex, 403, "text/plain", "Forbidden".getBytes(StandardCharsets.UTF_8));
            return;
        }
        File f = new File(root, relative);
        if (!f.isFile()) {
            send(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        send(ex, 200, contentType(f.getName()), Files.readAllBytes(f.toPath()));
    }

    /** File type by the ending of the name. */
    private static String contentType(String name) {
        String n = name.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    /** Sends the answer to the browser. */
    private static void send(HttpExchange ex, int status, String type, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** The user of a session token (used by tests). */
    public User userForTesting(String token) throws NotFoundException {
        return hub.users.findById(sessions.find(token));
    }
}
