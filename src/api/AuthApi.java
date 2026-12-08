package api;

import app.ServiceHub;
import exception.AIServiceException;
import exception.CampuslyException;
import exception.InvalidInputException;
import exception.UnauthorizedException;
import java.time.LocalDate;
import manager.ApiKeyManager;
import manager.AvailabilityCalculator;
import manager.CalendarManager;
import model.Post;
import model.User;
import util.JsonBuilder;
import util.TextUtil;

/**
 * /api/auth/... and /api/profile/...
 * Sign-up (simulated OTP), log in / out, the logged-in user, the Profile page
 * and other people's public profiles (with the email rule and free/busy week).
 */
public class AuthApi extends ApiHandler {
    private final SessionManager sessions;

    public AuthApi(ServiceHub hub, SessionManager sessions) {
        super(hub);
        this.sessions = sessions;
    }

    @Override
    public String handle(String action, ApiRequest r) throws CampuslyException {
        switch (action) {
            case "me": {
                if (r.getUser() == null) {
                    return okJson().put("loggedIn", false).put("demoAdmin", demoAdminAllowed(r)).toString();
                }
                return okJson().put("loggedIn", true).putRaw("user", r.getUser().toOwnJson())
                    .put("aiConfigured", hub.ai.isConfiguredFor(r.getUser().getId()))
                    .put("aiKeyLast4", hub.apiKeys.getLast4(r.getUser().getId())).toString();
            }
            case "savekey": {        // the user's own ILMU key; tested once before it is saved
                User u = needUser(r);
                String key = ApiKeyManager.checkFormat(r.get("key"));
                String warning = "";
                try {
                    hub.ai.testKey(key);
                } catch (AIServiceException e) {
                    if (e.getMessage().startsWith("the API key was not accepted")) {
                        throw new InvalidInputException("ILMU did not accept this API key. Please check it and try again.");
                    }
                    warning = e.getMessage();              // e.g. no internet: save it, but tell the user
                }
                hub.apiKeys.set(u.getId(), key);
                return okJson().put("last4", hub.apiKeys.getLast4(u.getId())).put("warning", warning).toString();
            }
            case "removekey": {
                hub.apiKeys.remove(needUser(r).getId());
                return okJson().put("aiConfigured", hub.ai.isConfigured()).toString();
            }
            case "sendcode": {
                hub.users.validateNewAccount(r.get("email"), r.get("password"), r.get("confirm"));
                String code = hub.otp.sendCode(r.get("email"));
                return okJson().put("demoCode", code).toString();      // shown only because the email is simulated
            }
            case "verify": {
                hub.otp.verify(r.get("email"), r.get("code"));
                User u = hub.users.register(r.get("email"), r.get("password"), r.get("confirm"));
                r.setNewSessionToken(sessions.create(u.getId()));
                return okJson().putRaw("user", u.toOwnJson()).toString();
            }
            case "login": {
                User u = hub.users.login(r.get("login"), r.get("password"));
                r.setNewSessionToken(sessions.create(u.getId()));
                return okJson().putRaw("user", u.toOwnJson()).toString();
            }
            case "demoadmin": {      // one-click Admin of the demo version: only on this computer, see demoAdminAllowed
                if (!r.isPost() || !demoAdminAllowed(r)) {
                    throw new UnauthorizedException("Demo Admin works only on the computer that runs Campusly.");
                }
                User u = hub.users.findById("admin");
                r.setNewSessionToken(sessions.create(u.getId()));
                return okJson().putRaw("user", u.toOwnJson()).toString();
            }
            case "logout": {
                r.setLogout(true);
                return ok();
            }
            case "save": {           // /api/profile/save
                User u = needUser(r);
                hub.users.updateProfile(u, r.get("studentId"), r.get("name"), r.get("university"), r.get("faculty"),
                    r.get("courseYear"), r.get("skills"), r.get("availability"), r.get("experience"), r.get("honours"));
                return okJson().putRaw("user", u.toOwnJson()).toString();
            }
            case "password": {
                hub.users.changePassword(needUser(r), r.get("current"), r.get("new"));
                return ok();
            }
            case "view": {           // /api/profile/view?id=U0002&week=2026-11-23
                User viewer = needUser(r);
                User target = hub.users.findById(r.get("id"));
                LocalDate week = weekParam(r);
                boolean[][] busy = hub.availability.busyGrid(target.getId(), week);
                return okJson().putRaw("profile", target.toPublicJson(hub.teams.canSeeEmail(viewer, target.getId())))
                    .put("self", viewer.getId().equals(target.getId()))
                    .putRaw("teams", teamsOf(target.getId()))
                    .put("weekStart", week.toString())
                    .putRaw("busy", AvailabilityCalculator.gridJson(busy)).toString();
            }
            default:
                return null;
        }
    }

    /** The page was opened on localhost. DEMO_ADMIN=0 in config.txt switches it off. */
    private boolean demoAdminAllowed(ApiRequest r) {
        return r.isLocal() && hub.config.getInt("DEMO_ADMIN", 1) == 1;
    }

    /** Teams this user hosts or belongs to: [{"id","title","role"}]. */
    private String teamsOf(String userId) {
        Post[] all = hub.posts.search("TEAM", "");
        String[] items = new String[all.length];
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            if (hub.teams.isMember(userId, all[i].getId())) {
                items[n] = new JsonBuilder().put("id", all[i].getId()).put("title", all[i].getTitle())
                    .put("role", all[i].isOwnedBy(userId) ? "Team leader" : "Member").put("status", all[i].getStatus()).toString();
                n++;
            }
        }
        return JsonBuilder.array(items, n);
    }

    /** ?week=YYYY-MM-DD -> Monday of that week; default this week. */
    static LocalDate weekParam(ApiRequest r) {
        String w = r.get("week");
        LocalDate d = LocalDate.now();
        if (!TextUtil.isBlank(w)) {
            try {
                d = LocalDate.parse(w);
            } catch (java.time.format.DateTimeParseException e) {
                d = LocalDate.now();
            }
        }
        return CalendarManager.mondayOf(d);
    }
}
