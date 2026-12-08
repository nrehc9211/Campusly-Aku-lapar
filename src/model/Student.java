package model;

import util.TextUtil;

/**
 * A normal student account. Can use every student feature,
 * but may only edit/delete their own posts.
 */
public class Student extends User {

    public Student(String userId, String studentId, String name, String email, String password,
                   String university, String faculty, String courseYear, String skills,
                   String availability, String experience, String honours) {
        super(userId, studentId, name, email, password, university, faculty, courseYear,
            skills, availability, experience, honours);
    }

    /** A brand-new account right after sign-up: only email and password are known. */
    public Student(String userId, String email, String password) {
        this(userId, "", "", email, password, "", "", "", "", "", "", "");
    }

    @Override
    public String getRole() {
        return "STUDENT";
    }

    @Override
    public boolean canManageAllPosts() {
        return false;
    }

    @Override
    public String[] getMenuOptions() {
        return new String[] {
            "Dashboard", "Teammate finder", "Lost & found", "Secondhand market", "Spectrum courses",
            "Calendar", "R\u00e9sum\u00e9 builder", "Campus assistant", "Settings & profile"
        };
    }

    /** Teammates need to see who you are, your skills and when you are free. */
    @Override
    public boolean isProfileComplete() {
        return !TextUtil.isBlank(name) && !TextUtil.isBlank(studentId)
            && !TextUtil.isBlank(skills) && !TextUtil.isBlank(availability);
    }
}
