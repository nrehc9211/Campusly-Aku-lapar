package model;

/** One line of the skills section: a = label ("Languages"), b = items ("Java, Python, SQL"). No dates, no bullets. */
public class SkillGroup extends ResumeEntry {

    public SkillGroup(String studentId, String a, String b, String c, String d, String start, String end, String bullets) {
        super(studentId, a, b, "", "", "", "", "");
    }

    @Override
    public String getKind() { return "SKILL"; }

    @Override
    public String getSectionTitle() { return "SKILLS"; }

    @Override
    public String getWhere() { return "Skills \u00b7 " + (a.isEmpty() ? "group" : a); }

    @Override
    public int checkProblems(String[] out, int n) {
        if (!b.isEmpty() && a.isEmpty()) {
            n = add(out, n, "warning", getWhere(), "Give this group a name, e.g. Languages.");
        }
        return n;
    }

    @Override
    public String toPlainText() {
        return (a.isEmpty() ? "" : a + ": ") + b + "\n";
    }
}
