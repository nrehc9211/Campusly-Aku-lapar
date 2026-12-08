package model;

/** Education: a = institution, b = degree and major, c = location, d = GPA, bullets = detail lines (coursework, awards). */
public class EducationEntry extends ResumeEntry {

    public EducationEntry(String studentId, String a, String b, String c, String d, String start, String end, String bullets) {
        super(studentId, a, b, c, d, start, end, bullets);
    }

    @Override
    public String getKind() { return "EDU"; }

    @Override
    public String getSectionTitle() { return "EDUCATION"; }

    @Override
    public String getWhere() { return "Education \u00b7 " + (a.isEmpty() ? "entry" : a); }

    @Override
    public int checkProblems(String[] out, int n) {
        if (a.isEmpty()) {
            n = add(out, n, "error", getWhere(), "Add the institution name.");
        }
        if (b.isEmpty()) {
            n = add(out, n, "error", getWhere(), "Add your degree and major.");
        }
        if (end.isEmpty()) {
            n = add(out, n, "warning", getWhere(), "Add an end date, or choose Expected.");
        }
        if (endBeforeStart()) {
            n = add(out, n, "error", getWhere(), "The end date is before the start date.");
        }
        return n;
    }

    @Override
    public String toPlainText() {
        return a + (c.isEmpty() ? "" : ", " + c) + "\n" + b + (getDateRange().isEmpty() ? "" : "  (" + getDateRange() + ")") + "\n"
            + (d.isEmpty() ? "" : "GPA: " + d + "\n") + bulletsText("  ");
    }
}
