package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * A student's Harvard-style resume: the contact header plus its blocks (ResumeEntry[] + counter).
 * The blocks are Education / Experience / Project / Skill objects in one array (polymorphism).
 * resumes.txt: studentId|fullName|email|phone|location|linkedin|website|updatedAt
 * The blocks are saved in resume_entries.txt (see ResumeEntry).
 */
public class Resume {
    public static final int MAX_ENTRIES = 40;
    /** Harvard order of the sections. */
    public static final String[] SECTION_ORDER = { "EDU", "EXP", "PROJ", "SKILL" };

    private String studentId;
    private String fullName, email, phone, location, linkedin, website;
    private String updatedAt;
    private ResumeEntry[] entries = new ResumeEntry[MAX_ENTRIES];
    private int entryCount = 0;

    public Resume(String studentId, String fullName, String email, String phone, String location,
                  String linkedin, String website, String updatedAt) {
        this.studentId = studentId;
        this.fullName = fullName;
        this.email = email;
        this.phone = phone;
        this.location = location;
        this.linkedin = linkedin;
        this.website = website;
        this.updatedAt = updatedAt;
    }

    /** Returns false when the resume is already full. */
    public boolean addEntry(ResumeEntry e) {
        if (entryCount == MAX_ENTRIES) {
            return false;
        }
        entries[entryCount] = e;
        entryCount++;
        return true;
    }

    /** Counts the entries of one kind (e.g. how many EDU blocks). */
    public int countKind(String kind) {
        int n = 0;
        for (int i = 0; i < entryCount; i++) {
            if (entries[i].getKind().equals(kind) && !entries[i].isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /**
     * The Resume check, ported from the harvard-resume project:
     * returns lines "error|where|message" or "warning|where|message".
     * Errors = something is clearly missing or wrong; warnings = suggestions.
     */
    public String[] check() {
        String[] out = new String[100];
        int n = 0;
        if (TextUtil.isBlank(fullName)) {
            n = ResumeEntry.add(out, n, "error", "Contact \u00b7 Full name", "Enter your full name.");
        }
        if (TextUtil.isBlank(email)) {
            n = ResumeEntry.add(out, n, "error", "Contact \u00b7 Email", "Enter an email address.");
        } else if (!TextUtil.isValidEmail(email)) {
            n = ResumeEntry.add(out, n, "error", "Contact \u00b7 Email", "This email doesn\u2019t look right, e.g. name@example.com.");
        }
        if (!TextUtil.isBlank(phone) && !phoneLooksOk(phone)) {
            n = ResumeEntry.add(out, n, "warning", "Contact \u00b7 Phone", "Use only digits, spaces, +, - and brackets.");
        }
        if (!TextUtil.isBlank(linkedin) && !linkedin.toLowerCase().contains("linkedin.com")) {
            n = ResumeEntry.add(out, n, "warning", "Contact \u00b7 LinkedIn", "This link doesn\u2019t go to linkedin.com.");
        }
        if (countKind("EDU") == 0) {
            n = ResumeEntry.add(out, n, "error", "Education", "Add at least one education entry.");
        }
        int bullets = 0, withStop = 0;
        for (int i = 0; i < entryCount; i++) {
            if (entries[i].isEmpty()) {
                continue;
            }
            n = entries[i].checkProblems(out, n);                     // polymorphism: each kind has its own rules
            if (!entries[i].getKind().equals("EDU")) {
                for (int k = 0; k < entries[i].getBulletCount(); k++) {
                    bullets++;
                    String b = entries[i].getBullet(k);
                    if (b.endsWith(".") || b.endsWith("!")) {
                        withStop++;
                    }
                }
            }
        }
        if (withStop > 0 && withStop < bullets) {
            n = ResumeEntry.add(out, n, "warning", "All bullets", "Some bullets end with a full stop and some don\u2019t. Pick one style for all of them.");
        }
        if (estimateLines() > 58) {
            n = ResumeEntry.add(out, n, "warning", "Whole r\u00e9sum\u00e9", "This is longer than one A4 page (about " + estimateLines()
                + " lines). Harvard style fits on one page: shorten or remove the weakest bullets.");
        }
        String[] result = new String[n];
        for (int i = 0; i < n; i++) {
            result[i] = out[i];
        }
        return result;
    }

    /** True if the phone number has only digits and usual signs. */
    private static boolean phoneLooksOk(String p) {
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (!Character.isDigit(c) && " +-()".indexOf(c) == -1) {
                return false;
            }
        }
        return true;
    }

    /** Rough page length: header + headings + 2 lines per entry + 1 per bullet (long bullets count twice). */
    public int estimateLines() {
        int lines = 3;
        for (int s = 0; s < SECTION_ORDER.length; s++) {
            if (countKind(SECTION_ORDER[s]) > 0) {
                lines += 2;
            }
        }
        for (int i = 0; i < entryCount; i++) {
            if (entries[i].isEmpty()) {
                continue;
            }
            lines += entries[i].getKind().equals("SKILL") ? 1 : 2;
            for (int k = 0; k < entries[i].getBulletCount(); k++) {
                lines += entries[i].getBullet(k).length() > 95 ? 2 : 1;
            }
        }
        return lines;
    }

    /** The whole resume as plain text in Harvard order (saved to output/ and used for the AI). */
    public String toPlainText() {
        String t = fullName.toUpperCase() + "\n" + joinContact() + "\n";
        for (int s = 0; s < SECTION_ORDER.length; s++) {
            boolean first = true;
            for (int i = 0; i < entryCount; i++) {
                if (entries[i].getKind().equals(SECTION_ORDER[s]) && !entries[i].isEmpty()) {
                    if (first) {
                        t += "\n" + entries[i].getSectionTitle() + "\n------------------------------------------------------------\n";
                        first = false;
                    }
                    t += entries[i].toPlainText();
                }
            }
        }
        return t;
    }

    /** The contact line under the name. */
    private String joinContact() {
        String[] parts = { location, email, phone, linkedin, website };
        String t = "";
        for (int i = 0; i < parts.length; i++) {
            if (!TextUtil.isBlank(parts[i])) {
                t += (t.isEmpty() ? "" : " | ") + parts[i].trim();
            }
        }
        return t;
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(studentId, fullName, email, phone, location, linkedin, website, updatedAt);
    }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        String[] items = new String[entryCount];
        for (int i = 0; i < entryCount; i++) {
            items[i] = entries[i].toJson();
        }
        return new JsonBuilder().put("fullName", fullName).put("email", email).put("phone", phone)
            .put("location", location).put("linkedin", linkedin).put("website", website).put("updatedAt", updatedAt)
            .putRaw("entries", JsonBuilder.array(items, items.length)).toString();
    }

    public String getStudentId() { return studentId; }
    public String getFullName() { return fullName; }
    public int getEntryCount() { return entryCount; }
    public ResumeEntry getEntry(int i) { return entries[i]; }
}

