package console;

import app.ServiceHub;
import exception.CampuslyException;
import exception.NotFoundException;
import exception.NoInfoFoundException;
import model.AIResult;
import model.Assignment;
import model.Course;
import model.Event;
import model.Student;
import model.Ticket;

/** Main menu of a student. */
public class StudentMenu extends TextMenu {
    private final Student me;

    public StudentMenu(ServiceHub hub, Console con, Student me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "STUDENT MENU - " + me.getDisplayName(); }

    @Override
    protected String getExitText() { return "Log out"; }

    @Override
    public String[] getOptions() {
        return new String[] { "Dashboard", "Teammate finder", "Lost & found", "Secondhand market", "Spectrum courses",
            "Calendar", "Resume", "Ask the campus assistant (AI)", "Question tickets", "Profile and password" };
    }

    @Override
    protected void choose(int n) throws CampuslyException {
        try {
            hub.users.findById(me.getId());
        } catch (NotFoundException e) {
            finish();
            throw new NotFoundException("This account was deleted.");
        }
        switch (n) {
            case 1: dashboard(); break;
            case 2: openMenu(new TeamMenu(hub, con, me)); break;
            case 3: openMenu(new PostMenu(hub, con, me, "LOSTFOUND")); break;
            case 4: openMenu(new PostMenu(hub, con, me, "SALE")); break;
            case 5: openMenu(new CourseMenu(hub, con, me)); break;
            case 6: openMenu(new CalendarMenu(hub, con, me)); break;
            case 7: openMenu(new ResumeMenu(hub, con, me)); break;
            case 8: assistant(); break;
            case 9: tickets(); break;
            default: openMenu(new ProfileMenu(hub, con, me)); break;
        }
    }

    /** Prints deadlines, attendance warnings and competitions. */
    private void dashboard() {
        con.print("Deadlines in the next 7 days:");
        Assignment[] soon = hub.courses.getUpcoming(me.getId(), 7);
        for (int i = 0; i < soon.length; i++) {
            con.print("  " + soon[i].getSummary());
        }
        if (soon.length == 0) {
            con.print("  none");
        }
        Course[] low = hub.courses.getLowAttendance(me.getId());
        for (int i = 0; i < low.length; i++) {
            con.print("  WARNING: attendance in " + low[i].getSummary() + " is " + low[i].getAttendancePercent() + "% (minimum 80%)");
        }
        con.print("Upcoming competitions:");
        Event[] ev = hub.events.getUpcoming();
        for (int i = 0; i < ev.length && i < 3; i++) {
            con.print("  " + ev[i].getDate() + "  " + ev[i].getName());
        }
        con.print("Open teams: " + hub.posts.countByType("TEAM", true) + ", items for sale: " + hub.posts.countByType("SALE", true)
            + ", requests waiting for you: " + hub.teams.countPendingForHost(me.getId()));
    }

    /** The same assistant as on the website; the chat history is shared too. */
    private void assistant() throws CampuslyException {
        String q = con.ask("Your question (max 300 characters)");
        try {
            AIResult r = hub.assistant.ask(me, q);
            hub.chat.add(me.getId(), "USER", q);
            hub.chat.add(me.getId(), "AI", r.getText(), r.getNote());
            show(r);
        } catch (NoInfoFoundException e) {
            hub.chat.add(me.getId(), "USER", q);
            hub.chat.add(me.getId(), "AI", e.getMessage());
            con.print("[NoInfoFoundException] " + e.getMessage());
            if (con.confirm("Send a question ticket?")) {
                con.print("  Ticket " + hub.tickets.create(me, q).getId() + " sent to the Admin.");
            }
        }
    }

    /** Shows this student's tickets and can send a new one. */
    private void tickets() throws CampuslyException {
        Ticket[] list = hub.tickets.getFor(me.getId());
        for (int i = 0; i < list.length; i++) {
            con.print("  " + list[i].getId() + (list[i].isOpen() ? " [OPEN] " : " [ANSWERED] ") + list[i].getQuestion());
            if (!list[i].isOpen()) {
                con.print("      Answer: " + list[i].getAnswer());
            }
        }
        if (list.length == 0) {
            con.print("  No tickets yet.");
        }
        String q = con.ask("New question (Enter = none)");
        if (!q.isEmpty()) {
            hub.guard.checkText("Question", q);
            con.print("  Ticket " + hub.tickets.create(me, q).getId() + " sent to the Admin.");
        }
    }
}
