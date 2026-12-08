package console;

import app.ServiceHub;
import exception.CampuslyException;
import manager.PostManager;
import model.Event;
import model.JoinRequest;
import model.Student;
import model.TeamFit;
import model.TeamPost;
import model.User;

/** Teammate finder: search, host, join, answer requests, confirm, close, delete. */
public class TeamMenu extends TextMenu {
    private final Student me;

    public TeamMenu(ServiceHub hub, Console con, Student me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "TEAMMATE FINDER"; }

    @Override
    public String[] getOptions() {
        return new String[] { "Search teams", "Find my fit (AI)", "Host a team", "Request to join a team", "My requests",
            "Answer requests for my team", "Team members", "Confirm my team", "Close my team", "Delete my team", "Add a competition" };
    }

    @Override
    protected void choose(int n) throws CampuslyException {
        switch (n) {
            case 1:
                show(hub.posts.searchTeams(con.ask("Keyword (Enter = all)"), "All"), "No teams found.");
                break;
            case 2: {
                TeamFit[] top = hub.teams.recommend(me, 3);
                show(hub.teamFit.recommend(me, top));
                break;
            }
            case 3: host(); break;
            case 4: {
                JoinRequest r = hub.teams.requestToJoin(me, id("Team ID"), con.ask("Message"));
                con.print("  Request " + r.getId() + " sent.");
                break;
            }
            case 5: showRequests(hub.teams.getRequestsByStudent(me.getId())); break;
            case 6: {
                showRequests(hub.teams.getRequestsForTeam(me, id("Your team ID")));
                String req = id("Request ID (Enter = back)");
                if (!req.isEmpty()) {
                    boolean yes = con.confirm("Accept");
                    hub.teams.respond(me, req, yes);
                    con.print(yes ? "  Accepted." : "  Rejected.");
                }
                break;
            }
            case 7: {
                User[] m = hub.teams.getMembers(id("Team ID"));
                for (int i = 0; i < m.length; i++) {
                    con.print("  " + (i == 0 ? "Leader  " : "Member  ") + m[i].getDisplayName() + " | " + m[i].getSkills()
                        + (hub.teams.canSeeEmail(me, m[i].getId()) ? " | " + m[i].getEmail() : ""));
                }
                break;
            }
            case 8:
                con.print("  Team confirmed. Calendars updated: " + hub.teams.confirmTeam(me, id("Your team ID")));
                break;
            case 9:
                hub.posts.closePost(me, id("Your team ID"), "TEAM");
                con.print("  Team closed.");
                break;
            case 10: {
                String t = id("Your team ID");
                if (con.confirm("Delete " + t)) {
                    hub.deletePost(me, t, "TEAM");
                    con.print("  Team deleted.");
                }
                break;
            }
            default: {
                Event e = hub.events.addEvent(me, con.ask("Competition name"), con.ask("Date (YYYY-MM-DD)"), con.ask("Organiser"), con.ask("Details (optional)"), "");
                con.print("  " + e.getId() + " saved. The Admin still has to verify it.");
                break;
            }
        }
    }

    /** Asks for an ID and changes it to capital letters. */
    private String id(String label) {
        return con.ask(label).toUpperCase();
    }

    /** Asks for the details of a new team and publishes it. */
    private void host() throws CampuslyException {
        manager.UserManager.requireCompleteProfile(me);
        con.printAll(PostManager.TEAM_CATEGORIES, "");
        Event[] ev = hub.events.getUpcoming();
        for (int i = 0; i < ev.length; i++) {
            con.print("  " + ev[i].getId() + "  " + ev[i].getDate() + "  " + ev[i].getName());
        }
        String event = id("Competition ID");
        hub.events.findById(event);
        TeamPost t = hub.posts.createTeamPost(me, con.ask("Team name"), con.ask("Category"), event, con.ask("About the idea"),
            con.ask("Skills needed (comma separated)"), con.ask("Availability"), askInt("Team size (2-10)"));
        con.print("  Team " + t.getId() + " is live.");
    }

    /** Prints join requests, one per line. */
    private void showRequests(JoinRequest[] r) {
        String[] lines = new String[r.length];
        for (int i = 0; i < r.length; i++) {
            lines[i] = r[i].getSummary();
        }
        con.printAll(lines, "No requests.");
    }
}
