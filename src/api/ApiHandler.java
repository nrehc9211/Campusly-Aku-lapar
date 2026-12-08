package api;

import app.ServiceHub;
import exception.CampuslyException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.Admin;
import model.Post;
import model.Student;
import model.User;
import util.JsonBuilder;
import util.JsonUtil;

/**
 * Abstract parent of every group of web API actions (inheritance hierarchy #4).
 * Each subclass (AuthApi, TeamApi, PostApi, StudyApi, HomeApi, AdminApi) overrides handle():
 * it reads the parameters, calls the managers (where all business rules are) and
 * returns JSON text. Errors are thrown as our own exceptions; the server turns them
 * into {"ok":false,"type":"...","error":"..."} for the page.
 */
public abstract class ApiHandler {
    protected final ServiceHub hub;

    public ApiHandler(ServiceHub hub) {
        this.hub = hub;
    }

    /** Returns JSON for the action, or null if this handler has no such action. */
    public abstract String handle(String action, ApiRequest r) throws CampuslyException;

    /** The logged-in user, or UnauthorizedException. */
    protected User needUser(ApiRequest r) throws UnauthorizedException {
        if (r.getUser() == null) {
            throw new UnauthorizedException("Please log in first.");
        }
        return r.getUser();
    }

    /** The logged-in student, or UnauthorizedException. */
    protected Student needStudent(ApiRequest r) throws UnauthorizedException {
        User u = needUser(r);
        if (!(u instanceof Student)) {
            throw new UnauthorizedException("This page is for students. Please use the Admin panel.");
        }
        return (Student) u;
    }

    /** The Admin, or UnauthorizedException. */
    protected Admin needAdmin(ApiRequest r) throws UnauthorizedException {
        User u = needUser(r);
        if (!(u instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can do this.");
        }
        return (Admin) u;
    }

    /** The reply of an action that returns no data. */
    protected static String ok() {
        return "{\"ok\":true}";
    }

    /** Starts a successful JSON reply. */
    protected static JsonBuilder okJson() {
        return new JsonBuilder().put("ok", true);
    }

    /** Adds one more field to a finished JSON object: {"a":1} -> {"a":1,"key":value}. */
    protected static String with(String json, String key, String valueJson) {
        return json.substring(0, json.length() - 1) + "," + JsonUtil.quote(key) + ":" + valueJson + "}";
    }

    /** Display name for a user ID. */
    protected String nameOf(String userId) {
        try {
            return hub.users.findById(userId).getDisplayName();
        } catch (NotFoundException e) {
            return "Deleted user";
        }
    }

    /** A post plus its poster's name and whether the viewer owns it. */
    protected String postJson(Post p, User viewer) {
        String j = with(p.toJson(), "ownerName", JsonUtil.quote(nameOf(p.getOwnerId())));
        return with(j, "mine", String.valueOf(viewer != null && p.isOwnedBy(viewer.getId())));
    }

    /** A list of posts as a JSON array. */
    protected String postsJson(Post[] list, User viewer) {
        String[] items = new String[list.length];
        for (int i = 0; i < list.length; i++) {
            items[i] = postJson(list[i], viewer);
        }
        return JsonBuilder.array(items, items.length);
    }
}
