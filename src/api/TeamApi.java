package api;

import app.ServiceHub;
import exception.CampuslyException;
import exception.InvalidInputException;
import exception.NotFoundException;
import java.time.LocalDate;
import manager.AvailabilityCalculator;
import manager.PostManager;
import model.AIResult;
import model.Event;
import model.JoinRequest;
import model.Post;
import model.Student;
import model.TeamFit;
import model.TeamPost;
import model.User;
import util.JsonBuilder;
import util.JsonUtil;

/**
 * /api/teams/... and /api/events/...
 * Teammate finder: list, details (public and host view), host, join, accept/reject,
 * confirm, close, delete, fit, "Find my fit", team availability and competitions.
 */
public class TeamApi extends ApiHandler {

    public TeamApi(ServiceHub hub) {
        super(hub);
    }

    @Override
    public String handle(String action, ApiRequest r) throws CampuslyException {
        switch (action) {
            case "list": return list(r);
            case "detail": return detail(r);
            case "create": {
                Student s = needStudent(r);
                hub.events.findById(r.get("eventId"));                       // must be a real competition
                TeamPost t = hub.posts.createTeamPost(s, r.get("name"), r.get("category"), r.get("eventId"),
                    r.get("description"), r.get("skills"), r.get("availability"), r.getInt("size", "Team size"));
                return okJson().put("id", t.getId()).toString();
            }
            case "join": {
                JoinRequest jr = hub.teams.requestToJoin(needStudent(r), r.get("id"), r.get("message"));
                return okJson().put("requestId", jr.getId()).toString();
            }
            case "respond": {
                hub.teams.respond(needStudent(r), r.get("requestId"), r.get("accept").equals("true"));
                return ok();
            }
            case "confirm": {
                int n = hub.teams.confirmTeam(needStudent(r), r.get("id"));
                return okJson().put("calendars", n).toString();
            }
            case "close": {
                hub.posts.closePost(needStudent(r), r.get("id"), "TEAM");
                return ok();
            }
            case "delete": {
                hub.deletePost(needUser(r), r.get("id"), "TEAM");
                return ok();
            }
            case "fit": {
                AIResult res = hub.teamFit.explain(needStudent(r), r.get("id"));
                return okJson().putRaw("fit", hub.teams.calculateFit(needStudent(r), r.get("id")).toJson())
                    .putRaw("ai", res.toJson()).toString();
            }
            case "recommend": {
                Student s = needStudent(r);
                TeamFit[] top = hub.teams.recommend(s, 3);
                AIResult res = hub.teamFit.recommend(s, top);
                String[] items = new String[top.length];
                for (int i = 0; i < top.length; i++) {
                    items[i] = with(top[i].toJson(), "team", postJson(hub.posts.findById(top[i].getTeamId()), s));
                }
                return okJson().putRaw("teams", JsonBuilder.array(items, items.length)).putRaw("ai", res.toJson()).toString();
            }
            case "applicantfree": return applicantFree(r);
            case "categories": {
                return okJson().putList("categories", PostManager.TEAM_CATEGORIES).toString();
            }
            // ----- competitions (/api/events/...) -----
            case "upcoming": {
                needUser(r);
                return okJson().putRaw("events", eventsJson(hub.events.getUpcoming())).toString();
            }
            case "add": {
                User u = needUser(r);
                int before = hub.events.getCount();
                Event e = hub.events.addEvent(u, r.get("name"), r.get("date"), r.get("organiser"), r.get("details"), r.get("link"));
                return okJson().putRaw("event", e.toJson()).put("duplicate", hub.events.getCount() == before).toString();
            }
            default:
                return null;
        }
    }

    /** A list of competitions as a JSON array. */
    static String eventsJson(Event[] list) {
        String[] items = new String[list.length];
        for (int i = 0; i < list.length; i++) {
            items[i] = list[i].toJson();
        }
        return JsonBuilder.array(items, items.length);
    }

    /** The competition of a team as JSON, or null if it was deleted. */
    private String eventOf(TeamPost t) {
        try {
            return hub.events.findById(t.getEventId()).toJson();
        } catch (NotFoundException e) {
            return "null";
        }
    }

    /** One team with its competition and the viewer's own request. */
    private String teamJson(TeamPost t, User viewer) {
        String j = with(postJson(t, viewer), "event", eventOf(t));
        JoinRequest mine = hub.teams.findRequest(viewer.getId(), t.getId());
        return with(j, "myRequest", mine == null ? "null" : JsonUtil.quote(mine.getStatus()));
    }

    /** Teams that match the search, and the requests this student sent. */
    private String list(ApiRequest r) throws CampuslyException {
        User u = needUser(r);
        Post[] teams = hub.posts.searchTeams(r.get("q"), r.get("category"));
        String[] items = new String[teams.length];
        for (int i = 0; i < teams.length; i++) {
            items[i] = teamJson((TeamPost) teams[i], u);
        }
        JoinRequest[] reqs = hub.teams.getRequestsByStudent(u.getId());
        String[] ri = new String[reqs.length];
        for (int i = 0; i < reqs.length; i++) {
            String title;
            try {
                title = hub.posts.findById(reqs[i].getTeamId()).getTitle();
            } catch (NotFoundException e) {
                title = "(deleted team)";
            }
            ri[i] = with(reqs[i].toJson(), "teamTitle", JsonUtil.quote(title));
        }
        return okJson().putRaw("teams", JsonBuilder.array(items, items.length))
            .putRaw("myRequests", JsonBuilder.array(ri, ri.length)).toString();
    }

    /** Public profile JSON of one member/applicant, using the email rule. */
    private String personJson(User viewer, User p) {
        return p.toPublicJson(hub.teams.canSeeEmail(viewer, p.getId()));
    }

    /** One team: members, shared free time and, for the host, the open requests. */
    private String detail(ApiRequest r) throws CampuslyException {
        User u = needUser(r);
        Post p = hub.posts.findById(r.get("id"));
        if (!(p instanceof TeamPost)) {
            throw new InvalidInputException(p.getId() + " is not a team post.");
        }
        TeamPost t = (TeamPost) p;
        User[] members = hub.teams.getMembers(t.getId());
        String[] mi = new String[members.length];
        String[] ids = new String[members.length];
        for (int i = 0; i < members.length; i++) {
            mi[i] = with(personJson(u, members[i]), "leader", String.valueOf(i == 0));
            ids[i] = members[i].getId();
        }
        LocalDate week = AuthApi.weekParam(r);
        String[] grids = new String[members.length];
        for (int i = 0; i < members.length; i++) {
            grids[i] = new JsonBuilder().put("id", ids[i]).put("name", members[i].getDisplayName())
                .put("role", i == 0 ? "Team leader" : "Member")
                .putRaw("busy", AvailabilityCalculator.gridJson(hub.availability.busyGrid(ids[i], week))).toString();
        }
        boolean[][] all = hub.availability.combinedBusy(ids, ids.length, week);
        JsonBuilder out = okJson().putRaw("team", teamJson(t, u))
            .put("isHost", t.isOwnedBy(u.getId())).put("isMember", hub.teams.isMember(u.getId(), t.getId()))
            .putRaw("members", JsonBuilder.array(mi, mi.length))
            .put("weekStart", week.toString())
            .putRaw("availability", JsonBuilder.array(grids, grids.length))
            .putRaw("everyone", AvailabilityCalculator.summaryJson(all));
        if (t.isOwnedBy(u.getId())) {                      // host view: join requests with fit
            JoinRequest[] reqs = hub.teams.getRequestsForTeam(u, t.getId());
            String[] ri = new String[reqs.length];
            int n = 0;
            for (int i = 0; i < reqs.length; i++) {
                if (!reqs[i].isPending()) {
                    continue;
                }
                try {
                    User a = hub.users.findById(reqs[i].getStudentId());
                    String fit = (a instanceof Student) ? hub.teams.calculateFit((Student) a, t.getId()).toJson() : "null";
                    ri[n] = with(with(reqs[i].toJson(), "applicant", personJson(u, a)), "fit", fit);
                    n++;
                } catch (NotFoundException e) {
                    // applicant account deleted
                }
            }
            out.putRaw("requests", JsonBuilder.array(ri, n));
        }
        return out.toString();
    }

    /** Team availability now vs. if the applicant joins (host only). */
    private String applicantFree(ApiRequest r) throws CampuslyException {
        User u = needStudent(r);
        TeamPost t = (TeamPost) hub.posts.findById(r.get("id"));
        if (!t.isOwnedBy(u.getId())) {
            throw new exception.UnauthorizedException("Only the team host can see this.");
        }
        User applicant = hub.users.findById(r.get("user"));
        User[] members = hub.teams.getMembers(t.getId());
        String[] ids = new String[members.length + 1];
        for (int i = 0; i < members.length; i++) {
            ids[i] = members[i].getId();
        }
        ids[members.length] = applicant.getId();
        LocalDate week = AuthApi.weekParam(r);
        boolean[][] now = hub.availability.combinedBusy(ids, members.length, week);
        boolean[][] with = hub.availability.combinedBusy(ids, members.length + 1, week);
        return okJson().put("members", members.length).putRaw("now", AvailabilityCalculator.summaryJson(now))
            .putRaw("withApplicant", AvailabilityCalculator.summaryJson(with)).toString();
    }
}
