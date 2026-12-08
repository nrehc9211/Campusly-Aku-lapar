package model;

/** Work, internship, club or volunteering: a = organisation, b = role, c = location, bullets = what you did. */
public class ExperienceEntry extends ResumeEntry {

    public ExperienceEntry(String studentId, String a, String b, String c, String d, String start, String end, String bullets) {
        super(studentId, a, b, c, d, start, end, bullets);
    }

    @Override
    public String getKind() { return "EXP"; }

    @Override
    public String getSectionTitle() { return "EXPERIENCE"; }

    @Override
    public String getWhere() { return "Experience \u00b7 " + (a.isEmpty() ? "entry" : a); }

    @Override
    public int checkProblems(String[] out, int n) {
        if (a.isEmpty()) {
            n = add(out, n, "error", getWhere(), "Add the organisation name.");
        }
        if (b.isEmpty()) {
            n = add(out, n, "error", getWhere(), "Add your role or title.");
        }
        if (start.isEmpty()) {
            n = add(out, n, "warning", getWhere(), "Add a start date so employers can see your timeline.");
        }
        if (end.isEmpty()) {
            n = add(out, n, "warning", getWhere(), "Add an end date, or choose Present.");
        }
        if (endBeforeStart()) {
            n = add(out, n, "error", getWhere(), "The end date is before the start date.");
        }
        if (bulletCount == 0) {
            n = add(out, n, "warning", getWhere(), "Add at least one bullet about what you did.");
        }
        return checkBulletWording(out, n);
    }

    @Override
    public String toPlainText() {
        return a + (c.isEmpty() ? "" : ", " + c) + "\n" + b + (getDateRange().isEmpty() ? "" : "  (" + getDateRange() + ")") + "\n"
            + bulletsText("  - ");
    }
}
