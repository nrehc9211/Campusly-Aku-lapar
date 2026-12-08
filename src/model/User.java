package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * Abstract parent of every account (inheritance hierarchy #1).
 * Student and Admin override getRole(), canManageAllPosts(), getMenuOptions()
 * and isProfileComplete(), so the same code behaves differently for each role.
 *
 * Every account has an internal ID (U0001, U0002, ... or "admin") that never changes.
 * The student ID (matric number) is optional and is filled in later on the Profile page.
 *
 * users.txt line:
 * ROLE|userId|studentId|name|email|password|university|faculty|courseYear|skills|availability|experience|honours
 */
public abstract class User {
    protected String userId;
    protected String studentId;
    protected String name;
    protected String email;
    protected String password;      // plain text: for the assignment only
    protected String university;
    protected String faculty;
    protected String courseYear;
    protected String skills;        // comma separated, e.g. "Java,Python"
    protected String availability;  // e.g. "weekday evenings"
    protected String experience;
    protected String honours;

    public User(String userId, String studentId, String name, String email, String password,
                String university, String faculty, String courseYear, String skills,
                String availability, String experience, String honours) {
        this.userId = userId;
        this.studentId = studentId;
        this.name = name;
        this.email = email;
        this.password = password;
        this.university = university;
        this.faculty = faculty;
        this.courseYear = courseYear;
        this.skills = skills;
        this.availability = availability;
        this.experience = experience;
        this.honours = honours;
    }

    /** "STUDENT" or "ADMIN" (first field in users.txt). */
    public abstract String getRole();

    /** Admin can delete any post; a Student only their own. */
    public abstract boolean canManageAllPosts();

    /** The menu (screens) this kind of user can open. */
    public abstract String[] getMenuOptions();

    /** Student: name, student ID, skills and availability are needed to use teams. Admin: always true. */
    public abstract boolean isProfileComplete();

    /** True if the password is right. */
    public boolean checkPassword(String attempt) {
        return password.equals(attempt);
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(getRole(), userId, studentId, name, email, password, university, faculty,
            courseYear, skills, availability, experience, honours);
    }

    /** Name to show; before the profile is filled in, the part of the email before '@'. */
    public String getDisplayName() {
        if (!TextUtil.isBlank(name)) {
            return name;
        }
        int at = email.indexOf('@');
        return at > 0 ? email.substring(0, at) : email;
    }

    public String getInitials() {
        String[] parts = getDisplayName().trim().split("\\s+");
        String s = parts[0].substring(0, 1);
        if (parts.length > 1) {
            s += parts[parts.length - 1].substring(0, 1);
        }
        return s.toUpperCase();
    }

    /** How complete the profile is, in percent (for the "Complete your profile" bar). */
    public int getProfilePercent() {
        String[] fields = { name, studentId, university, faculty, courseYear, skills, availability, experience, honours };
        int filled = 0;
        for (int i = 0; i < fields.length; i++) {
            if (!TextUtil.isBlank(fields[i])) {
                filled++;
            }
        }
        return filled * 100 / fields.length;
    }

    public String getSummary() {
        return userId + " | " + getDisplayName() + " | " + email + " | " + getRole();
    }

    /**
     * Public profile as JSON. Student ID and password are never included.
     * The email is included only when showEmail is true (decided by the backend rules).
     */
    public String toPublicJson(boolean showEmail) {
        return new JsonBuilder()
            .put("id", userId).put("name", getDisplayName()).put("initials", getInitials())
            .put("role", getRole()).put("university", university).put("faculty", faculty)
            .put("courseYear", courseYear).putList("skills", getSkillList()).put("availability", availability)
            .put("experience", experience).put("honours", honours)
            .put("email", showEmail ? email : null).toString();
    }

    /** The user's own data (for the Profile page), including the student ID. */
    public String toOwnJson() {
        return new JsonBuilder()
            .put("id", userId).put("studentId", studentId).put("name", name).put("displayName", getDisplayName())
            .put("initials", getInitials()).put("email", email).put("role", getRole())
            .put("university", university).put("faculty", faculty).put("courseYear", courseYear)
            .put("skills", skills).put("availability", availability).put("experience", experience)
            .put("honours", honours).put("profilePercent", getProfilePercent())
            .put("profileComplete", isProfileComplete()).putList("menu", getMenuOptions()).toString();
    }

    public String[] getSkillList() {
        return TextUtil.splitList(skills);
    }

    public String getId() { return userId; }
    public String getStudentId() { return studentId; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getUniversity() { return university; }
    public String getFaculty() { return faculty; }
    public String getCourseYear() { return courseYear; }
    public String getSkills() { return skills; }
    public String getAvailability() { return availability; }
    public String getExperience() { return experience; }
    public String getHonours() { return honours; }

    /** Replaces the profile after UserManager checked it. */
    public void setProfile(String studentId, String name, String university, String faculty, String courseYear,
                           String skills, String availability, String experience, String honours) {
        this.studentId = studentId;
        this.name = name;
        this.university = university;
        this.faculty = faculty;
        this.courseYear = courseYear;
        this.skills = skills;
        this.availability = availability;
        this.experience = experience;
        this.honours = honours;
    }

    public void setPassword(String password) { this.password = password; }
}
