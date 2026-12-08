package console;

import app.ServiceHub;
import exception.CampuslyException;
import model.Admin;
import model.Student;
import model.User;

/** First menu: log in or create an account, then the menu of that role. */
public class WelcomeMenu extends TextMenu {

    public WelcomeMenu(ServiceHub hub, Console con) {
        super(hub, con);
    }

    @Override
    public String getTitle() { return "CAMPUSLY - STUDENT SERVICE HUB"; }

    @Override
    public String[] getOptions() { return new String[] { "Log in", "Create account" }; }

    @Override
    protected String getExitText() { return "Stop Campusly"; }

    @Override
    protected void choose(int n) throws CampuslyException {
        if (n == 1) {
            String login = con.ask("Email or student ID");
            openFor(hub.users.login(login, con.ask("Password")));
        } else {
            String email = con.ask("Email");
            String password = con.ask("Password (min 6, not your real UM password)");
            String again = con.ask("Password again");
            hub.users.validateNewAccount(email, password, again);
            con.print("  Demo: the code that would be emailed is " + hub.otp.sendCode(email));
            hub.otp.verify(email, con.ask("6-digit code"));
            openFor(hub.users.register(email, password, again));
        }
    }

    /** The role decides which menu opens. */
    private void openFor(User u) {
        con.print("Welcome, " + u.getDisplayName() + "!");
        TextMenu menu = u instanceof Admin ? new AdminMenu(hub, con, (Admin) u) : new StudentMenu(hub, con, (Student) u);
        openMenu(menu);
    }
}
