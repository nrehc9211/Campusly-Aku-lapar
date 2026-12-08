package console;

import app.ServiceHub;
import exception.CampuslyException;
import model.Student;

/** Profile and password of the student. */
public class ProfileMenu extends TextMenu {
    private final Student me;

    public ProfileMenu(ServiceHub hub, Console con, Student me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "PROFILE (" + me.getProfilePercent() + "% complete)"; }

    @Override
    public String[] getOptions() { return new String[] { "Show my profile", "Edit my profile", "Change password" }; }

    @Override
    protected void choose(int n) throws CampuslyException {
        if (n == 1) {
            con.print("  Name: " + me.getName() + "\n  Student ID: " + me.getStudentId() + "\n  Email: " + me.getEmail() + "\n  University: " + me.getUniversity()
                + "\n  Faculty: " + me.getFaculty() + "\n  Course / year: " + me.getCourseYear() + "\n  Skills: " + me.getSkills() + "\n  Availability: " + me.getAvailability()
                + "\n  Experience: " + me.getExperience() + "\n  Honours: " + me.getHonours());
        } else if (n == 2) {
            con.print("  Press Enter to keep the old value.");
            hub.users.updateProfile(me, keep("Student ID", me.getStudentId()), keep("Full name", me.getName()), keep("University", me.getUniversity()),
                keep("Faculty", me.getFaculty()), keep("Course / year", me.getCourseYear()), keep("Skills", me.getSkills()),
                keep("Availability", me.getAvailability()), keep("Experience", me.getExperience()), keep("Honours", me.getHonours()));
            con.print("  Saved.");
        } else {
            hub.users.changePassword(me, con.ask("Current password"), con.ask("New password"));
            con.print("  Password changed.");
        }
    }

    /** Asks for a value; an empty answer keeps the old one. */
    private String keep(String label, String old) {
        String v = con.ask(label + " [" + old + "]");
        return v.isEmpty() ? old : v;
    }
}
