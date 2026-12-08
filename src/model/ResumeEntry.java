package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * One block of a Harvard-style resume (inheritance hierarchy #4).
 *   EducationEntry  - institution, degree, location, GPA, detail lines
 *   ExperienceEntry - organisation, role, location, bullet points
 *   ProjectEntry    - project name, tech stack, link, date, bullet points
 *   SkillGroup      - a label and its items, e.g. "Languages: Java, Python"
 * The four kinds share the same six text slots (a, b, c, d, start, end) and a bullet list,
 * so they can live in ONE ResumeEntry[] array and ONE file. Each subclass says what the slots mean
 * and overrides getKind(), getSectionTitle(), checkProblems() and toPlainText() (polymorphism).
 *
 * resume_entries.txt: studentId|KIND|a|b|c|d|start|end|bullets   (bullets are separated by new lines)
 * Dates: "2024-09", "2024", "" ; an end date may also be "PRESENT" or "EXPECTED 2027-06".
 */
public abstract class ResumeEntry {
    public static final int MAX_BULLETS = 8;
    public static final int MAX_BULLET_LENGTH = 300;
    private static final String[] MONTHS = { "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec" };
    /** Weak openings that hide what the student actually did. */
    private static final String[] WEAK_STARTS = { "responsible for", "worked on", "helped with", "helped to", "in charge of",
        "duties included", "tasked with", "involved in", "i was", "i " };

    protected String studentId;
    protected String a, b, c, d;
    protected String start, end;
    protected String[] bullets;
    protected int bulletCount;

    protected ResumeEntry(String studentId, String a, String b, String c, String d, String start, String end, String bulletText) {
        this.studentId = studentId;
        this.a = a.trim();
        this.b = b.trim();
        this.c = c.trim();
        this.d = d.trim();
        this.start = start.trim();
        this.end = end.trim();
        this.bullets = new String[MAX_BULLETS];
        this.bulletCount = 0;
        String[] lines = bulletText.split("\n");
        for (int i = 0; i < lines.length && bulletCount < MAX_BULLETS; i++) {
            if (!lines[i].trim().isEmpty()) {
                bullets[bulletCount] = lines[i].trim();
                bulletCount++;
            }
        }
    }

    /** Makes the right subclass from a KIND word (used when loading the file and when saving from the web page). */
    public static ResumeEntry create(String kind, String studentId, String a, String b, String c, String d,
                                     String start, String end, String bullets) {
        switch (kind) {
            case "EDU": return new EducationEntry(studentId, a, b, c, d, start, end, bullets);
            case "EXP": return new ExperienceEntry(studentId, a, b, c, d, start, end, bullets);
            case "PROJ": return new ProjectEntry(studentId, a, b, c, d, start, end, bullets);
            case "SKILL": return new SkillGroup(studentId, a, b, c, d, start, end, bullets);
            default: return null;
        }
    }

    /** EDU, EXP, PROJ or SKILL. */
    public abstract String getKind();

    /** The Harvard section heading this entry goes under, e.g. "EDUCATION". */
    public abstract String getSectionTitle();

    /** The name shown in the Resume check, e.g. "Experience - Grab". */
    public abstract String getWhere();

    /**
     * Adds this entry's problems to the list as "error|where|message" or "warning|where|message".
     * Errors are things a recruiter would notice at once (missing name of the company...).
     */
    public abstract int checkProblems(String[] out, int n);

    /** The entry as plain text (for the AI prompt and the txt copy). */
    public abstract String toPlainText();

    /** True when every slot is empty (such an entry is not printed). */
    public boolean isEmpty() {
        return a.isEmpty() && b.isEmpty() && c.isEmpty() && d.isEmpty() && start.isEmpty() && end.isEmpty() && bulletCount == 0;
    }

    // ---------- shared helpers for the subclasses ----------

    /** "2024-09" -> "Sep 2024", "PRESENT" -> "Present", "EXPECTED 2027-06" -> "Expected Jun 2027". */
    public static String formatDate(String date) {
        if (date == null || date.isEmpty()) {
            return "";
        }
        if (date.equals("PRESENT")) {
            return "Present";
        }
        if (date.startsWith("EXPECTED ")) {
            return "Expected " + formatDate(date.substring(9));
        }
        if (date.length() == 7) {
            int m = Integer.parseInt(date.substring(5, 7));
            return MONTHS[m - 1] + " " + date.substring(0, 4);
        }
        return date;
    }

    /** "Sep 2024 - Present". */
    public String getDateRange() {
        String s = formatDate(start), e = formatDate(end);
        if (!s.isEmpty() && !e.isEmpty()) {
            return s + " \u2013 " + e;
        }
        return s.isEmpty() ? e : s;
    }

    /** Checks the date text format; throws for anything else, so broken dates never get saved. */
    public static boolean isValidDate(String date, boolean endDate) {
        String t = date == null ? "" : date.trim();
        if (t.isEmpty() || (endDate && t.equals("PRESENT"))) {
            return true;
        }
        if (endDate && t.startsWith("EXPECTED ")) {
            t = t.substring(9);
        }
        if (t.length() != 4 && t.length() != 7) {
            return false;
        }
        try {
            int y = Integer.parseInt(t.substring(0, 4));
            if (y < 1950 || y > 2100) {
                return false;
            }
            if (t.length() == 7) {
                int m = Integer.parseInt(t.substring(5, 7));
                return t.charAt(4) == '-' && m >= 1 && m <= 12;
            }
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** The end date is before the start date (both real dates). */
    protected boolean endBeforeStart() {
        String e = end.startsWith("EXPECTED ") ? end.substring(9) : end;
        if (start.isEmpty() || e.isEmpty() || e.equals("PRESENT")) {
            return false;
        }
        String s7 = start.length() == 4 ? start + "-01" : start;
        String e7 = e.length() == 4 ? e + "-12" : e;
        return e7.compareTo(s7) < 0;
    }

    /** Adds one problem line if there is still room in the array. */
    protected static int add(String[] out, int n, String severity, String where, String message) {
        if (n < out.length) {
            out[n] = severity + "|" + where + "|" + message;
            return n + 1;
        }
        return n;
    }

    /** Warns about bullets that start with a weak phrase like "Responsible for". */
    protected int checkBulletWording(String[] out, int n) {
        for (int i = 0; i < bulletCount; i++) {
            String low = bullets[i].toLowerCase();
            for (int k = 0; k < WEAK_STARTS.length; k++) {
                if (low.startsWith(WEAK_STARTS[k])) {
                    n = add(out, n, "warning", getWhere(), "\u201c" + TextUtil.shorten(bullets[i], 40) + "\u201d starts with \u201c"
                        + bullets[i].substring(0, WEAK_STARTS[k].trim().length()) + "\u201d. Say what you did: Built\u2026, Led\u2026, Reduced\u2026");
                    break;
                }
            }
        }
        return n;
    }

    /** The bullet points as text lines. */
    protected String bulletsText(String prefix) {
        String t = "";
        for (int i = 0; i < bulletCount; i++) {
            t += prefix + bullets[i] + "\n";
        }
        return t;
    }

    public String getBulletsJoined() {
        String t = "";
        for (int i = 0; i < bulletCount; i++) {
            t += (i == 0 ? "" : "\n") + bullets[i];
        }
        return t;
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(studentId, getKind(), a, b, c, d, start, end, getBulletsJoined());
    }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        String[] items = new String[bulletCount];
        for (int i = 0; i < bulletCount; i++) {
            items[i] = util.JsonUtil.quote(bullets[i]);
        }
        return new JsonBuilder().put("kind", getKind()).put("a", a).put("b", b).put("c", c).put("d", d)
            .put("start", start).put("end", end).putRaw("bullets", JsonBuilder.array(items, items.length)).toString();
    }

    public String getStudentId() { return studentId; }
    public int getBulletCount() { return bulletCount; }
    public String getBullet(int i) { return bullets[i]; }
}
