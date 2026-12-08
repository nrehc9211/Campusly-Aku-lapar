package console;

import app.ServiceHub;
import exception.CampuslyException;
import ai.AILogger;
import model.Admin;
import model.Event;
import model.FaqEntry;
import model.Ticket;
import model.User;
import util.TextUtil;

/** Menu of the Admin. Every manager checks the role again. */
public class AdminMenu extends TextMenu {
    private final Admin me;

    public AdminMenu(ServiceHub hub, Console con, Admin me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "ADMIN MENU"; }

    @Override
    protected String getExitText() { return "Log out"; }

    @Override
    public String[] getOptions() {
        return new String[] { "Overview", "Show posts", "Delete a post", "Show users", "Unlock a user", "Delete a user", "Show campus FAQ", "Add FAQ entry",
            "Delete FAQ entry", "Question tickets", "Show competitions", "Verify a competition", "Delete a competition", "Generate report", "AI log", "Contact messages" };
    }

    @Override
    protected void choose(int n) throws CampuslyException {
        switch (n) {
            case 1:
                con.print("  Students " + hub.users.countByRole("STUDENT") + ", open teams " + hub.posts.countByType("TEAM", true) + ", items for sale "
                    + hub.posts.countByType("SALE", true) + ", open tickets " + hub.tickets.countOpen() + ", unverified competitions " + hub.events.countUnverified()
                    + ", AI replies " + AILogger.countAll());
                break;
            case 2: show(hub.posts.search("ALL", con.ask("Keyword (Enter = all)")), "No posts."); break;
            case 3: {
                String id = con.ask("Post ID").toUpperCase();
                if (con.confirm("Delete " + id)) {
                    hub.deletePost(me, id, "ALL");
                    con.print("  Deleted.");
                }
                break;
            }
            case 4: {
                User[] u = hub.users.getAllUsers(me);
                for (int i = 0; i < u.length; i++) {
                    con.print("  " + u[i].getSummary() + (hub.users.isLocked(u[i]) ? " | LOCKED" : ""));
                }
                break;
            }
            case 5:
                hub.users.unlock(me, con.ask("User ID").toUpperCase());
                con.print("  Unlocked.");
                break;
            case 6: {
                String id = con.ask("User ID").toUpperCase();
                if (con.confirm("Delete account " + id)) {
                    hub.users.deleteUser(me, id);
                    hub.tickets.removeFor(id);
                    hub.google.removeAll(id);
                    hub.apiKeys.remove(id);
                    con.print("  Deleted.");
                }
                break;
            }
            case 7: {
                FaqEntry[] f = hub.faq.getAll();
                for (int i = 0; i < f.length; i++) {
                    con.print("  " + (i + 1) + ". [" + f[i].getKeywordText() + "] " + TextUtil.shorten(f[i].getAnswer(), 120));
                }
                con.print("  Built-in questions: " + hub.faq.getGuideCount());
                break;
            }
            case 8:
                hub.faq.add(me, con.ask("Keywords (comma separated)"), con.ask("Answer"));
                con.print("  Added.");
                break;
            case 9:
                hub.faq.delete(me, askInt("Entry number"));
                con.print("  Deleted.");
                break;
            case 10: tickets(); break;
            case 11: {
                Event[] e = hub.events.getAll();
                for (int i = 0; i < e.length; i++) {
                    con.print("  " + e[i].getId() + "  " + e[i].getDate() + "  " + e[i].getName() + (e[i].isVerified() ? " [VERIFIED]" : " [UNVERIFIED]"));
                }
                break;
            }
            case 12:
                hub.events.verify(me, con.ask("Competition ID").toUpperCase());
                con.print("  Verified.");
                break;
            case 13: {
                String id = con.ask("Competition ID").toUpperCase();
                if (con.confirm("Delete " + id)) {
                    hub.events.delete(me, id);
                    con.print("  Deleted.");
                }
                break;
            }
            case 14: con.print(hub.reports.generate(me)); break;
            case 15: con.printAll(AILogger.readLog(me), "The AI log is empty."); break;
            default: messages(); break;
        }
    }

    /** Lists the contact messages and marks one as done. */
    private void messages() throws CampuslyException {
        model.ContactMessage[] list = hub.contact.getAll(me);
        String[] lines = new String[list.length];
        for (int i = 0; i < list.length; i++) {
            lines[i] = list[i].getSummary();
        }
        con.printAll(lines, "No messages.");
        String id = con.ask("Message to mark as done (Enter = back)").toUpperCase();
        if (!id.isEmpty()) {
            hub.contact.markDone(me, id);
            con.print("  Done.");
        }
    }

    /** Lists the question tickets and answers one of them. */
    private void tickets() throws CampuslyException {
        Ticket[] t = hub.tickets.getAll(me);
        for (int i = 0; i < t.length; i++) {
            con.print("  " + t[i].getId() + (t[i].isOpen() ? " [OPEN] " : " [ANSWERED] ") + t[i].getQuestion());
        }
        String id = con.ask(t.length == 0 ? "No tickets. Press Enter" : "Ticket to answer (Enter = back)").toUpperCase();
        if (!id.isEmpty()) {
            String answer = con.ask("Answer");
            String keywords = con.ask("Keywords to add it to the Campus FAQ (Enter = no)");
            if (!keywords.isEmpty()) {
                hub.faq.add(me, keywords, answer);
            }
            hub.tickets.answer(me, id, answer);
            con.print("  Answered.");
        }
    }
}
