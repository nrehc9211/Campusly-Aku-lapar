package model;

/**
 * The preset admin account (stored in users.txt).
 * Can see and delete any post, view users, manage the FAQ and competitions,
 * make reports and read the AI log.
 */
public class Admin extends User {

    public Admin(String userId, String name, String email, String password) {
        super(userId, "", name, email, password, "Universiti Malaya", "", "", "", "", "", "");
    }

    @Override
    public String getRole() {
        return "ADMIN";
    }

    @Override
    public boolean canManageAllPosts() {
        return true;
    }

    @Override
    public String[] getMenuOptions() {
        return new String[] { "Overview", "Posts", "Users", "Campus FAQ", "Competitions", "Report", "AI log" };
    }

    @Override
    public boolean isProfileComplete() {
        return true;
    }
}
