package model;

/** A project: a = name, b = tech stack ("Java, React"), c = link, start = date, bullets = what it does / what you built. */
public class ProjectEntry extends ResumeEntry {

    public ProjectEntry(String studentId, String a, String b, String c, String d, String start, String end, String bullets) {
        super(studentId, a, b, c, d, start, end, bullets);
    }

    @Override
    public String getKind() { return "PROJ"; }

    @Override
    public String getSectionTitle() { return "PROJECTS"; }

    @Override
    public String getWhere() { return "Projects \u00b7 " + (a.isEmpty() ? "entry" : a); }

    @Override
    public int checkProblems(String[] out, int n) {
        if (a.isEmpty()) {
            n = add(out, n, "error", getWhere(), "Add the project name.");
        }
        if (!c.isEmpty() && (c.indexOf('.') == -1 || c.indexOf(' ') != -1)) {
            n = add(out, n, "error", getWhere(), "This doesn\u2019t look like a web address. Example: github.com/you/project");
        }
        if (bulletCount == 0) {
            n = add(out, n, "warning", getWhere(), "Add a bullet that says what the project does and what you built.");
        }
        return checkBulletWording(out, n);
    }

    @Override
    public String toPlainText() {
        return a + (b.isEmpty() ? "" : " | " + b) + (formatDate(start).isEmpty() ? "" : "  (" + formatDate(start) + ")") + "\n"
            + (c.isEmpty() ? "" : c + "\n") + bulletsText("  - ");
    }
}
