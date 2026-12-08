package console;

import app.ServiceHub;
import exception.CampuslyException;
import model.Post;
import model.Student;
import model.User;

/** Lost & found (group LOSTFOUND) or secondhand market (group SALE). Photos can be added on the website. */
public class PostMenu extends TextMenu {
    private final Student me;
    private final String group;

    public PostMenu(ServiceHub hub, Console con, Student me, String group) {
        super(hub, con);
        this.me = me;
        this.group = group;
    }

    /** True in the market, false in lost & found. */
    private boolean sale() {
        return group.equals("SALE");
    }

    @Override
    public String getTitle() { return sale() ? "SECONDHAND MARKET" : "LOST & FOUND"; }

    @Override
    public String[] getOptions() {
        return new String[] { "Search", sale() ? "Sell an item" : "Report an item", "Contact the owner of a post", "Edit my post",
            sale() ? "Mark my item as sold" : "Mark my item as returned", "Delete my post" };
    }

    @Override
    protected void choose(int n) throws CampuslyException {
        if (n == 1) {
            String k = con.ask("Keyword (Enter = all)");
            show(sale() ? hub.posts.searchMarket(k, 0) : hub.posts.searchLostFound(k, "", ""), "Nothing found.");
            return;
        }
        if (n == 2) {
            Post p = sale()
                ? hub.posts.createSalePost(me, con.ask("Title"), con.ask("Description"), askPrice("Price (RM)"), con.ask("Condition"), con.ask("Category"), con.ask("Pickup place"))
                : hub.posts.createLostFoundPost(me, con.ask("LOST or FOUND").toUpperCase(), con.ask("Title"), con.ask("Category"), con.ask("Location"),
                    con.ask("Date (YYYY-MM-DD)"), con.ask("Description"));
            con.print("  Saved: " + p.getSummary());
            return;
        }
        String id = con.ask("Post ID").toUpperCase();
        switch (n) {
            case 3: {
                User u = hub.getPosterContact(me, id, group);
                con.print("  " + u.getDisplayName() + ": " + u.getEmail());
                break;
            }
            case 4:
                hub.posts.editPost(me, id, group, con.ask("New title"), con.ask("New description"));
                if (sale()) {
                    hub.posts.editPrice(me, id, askPrice("New price (RM)"));
                }
                con.print("  Saved.");
                break;
            case 5:
                hub.posts.closePost(me, id, group);
                con.print("  Done.");
                break;
            default:
                if (con.confirm("Delete " + id)) {
                    hub.deletePost(me, id, group);
                    con.print("  Deleted.");
                }
                break;
        }
    }
}
