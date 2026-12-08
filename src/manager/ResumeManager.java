package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import model.Resume;
import model.ResumeEntry;
import model.Student;
import util.FileManager;
import util.TextUtil;

/**
 * Stores each student's Harvard-style resume (Resume[] + counter). One resume per student:
 * saving again replaces the old one.
 * resumes.txt         - the contact header (see Resume)
 * resume_entries.txt  - the education / experience / project / skill blocks (see ResumeEntry)
 */
public class ResumeManager {
    private static final int MAX_RESUMES = 200;

    private Resume[] resumes = new Resume[MAX_RESUMES];
    private int resumeCount = 0;

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        resumeCount = 0;
        String[] lines = FileManager.readLines(FileManager.RESUMES_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 8 || resumeCount == MAX_RESUMES) {
                continue;                                   // also skips lines of the old (pre-Harvard) format
            }
            resumes[resumeCount] = new Resume(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7]);
            resumeCount++;
        }
        lines = FileManager.readLines(FileManager.RESUME_ENTRIES_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 9) {
                continue;
            }
            int idx = indexOf(f[0]);
            ResumeEntry e = ResumeEntry.create(f[1], f[0], f[2], f[3], f[4], f[5], f[6], f[7], f[8]);
            if (idx != -1 && e != null) {
                resumes[idx].addEntry(e);
            }
        }
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[resumeCount];
        int total = 0;
        for (int i = 0; i < resumeCount; i++) {
            lines[i] = resumes[i].toFileLine();
            total += resumes[i].getEntryCount();
        }
        FileManager.writeLines(FileManager.RESUMES_FILE, lines, resumeCount);

        String[] entryLines = new String[total];
        int k = 0;
        for (int i = 0; i < resumeCount; i++) {
            for (int j = 0; j < resumes[i].getEntryCount(); j++) {
                entryLines[k] = resumes[i].getEntry(j).toFileLine();
                k++;
            }
        }
        FileManager.writeLines(FileManager.RESUME_ENTRIES_FILE, entryLines, k);
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String studentId) {
        for (int i = 0; i < resumeCount; i++) {
            if (resumes[i].getStudentId().equals(studentId)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Saves the whole resume sent by the web page. 'data' is our own line format, one block per line,
     * every field escaped like the txt files (TextUtil.escape):
     *   CONTACT|fullName|email|phone|location|linkedin|website
     *   EDU|institution|degree|location|gpa|start|end|details      (details/bullets: lines joined by \n)
     *   EXP|organisation|role|location||start|end|bullets
     *   PROJ|name|techStack|link||date||bullets
     *   SKILL|label|items
     * Hard rules (thrown as InvalidInputException): a CONTACT line, field lengths, date format,
     * at most 40 blocks and 8 bullets of 300 characters each. Softer things are in check().
     */
    public Resume saveResume(Student s, String data) throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        if (TextUtil.isBlank(data)) {
            throw new InvalidInputException("The r\u00e9sum\u00e9 is empty.");
        }
        String[] lines = data.replace("\r", "").split("\n");
        Resume r = null;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].startsWith("CONTACT|")) {
                String[] f = pad(TextUtil.fields(lines[i]), 7);
                r = new Resume(s.getId(), limit("Full name", f[1], 60), limit("Email", f[2], 80), limit("Phone", f[3], 30),
                    limit("Location", f[4], 60), limit("LinkedIn", f[5], 120), limit("Website", f[6], 120), TextUtil.now());
            }
        }
        if (r == null) {
            throw new InvalidInputException("The contact details are missing.");
        }
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().isEmpty() || lines[i].startsWith("CONTACT|")) {
                continue;
            }
            String[] f = pad(TextUtil.fields(lines[i]), 8);
            String kind = f[0];
            String bullets = f[7];
            if (kind.equals("SKILL")) {                        // SKILL|label|items
                bullets = "";
            }
            if (!ResumeEntry.isValidDate(f[5], false) || !ResumeEntry.isValidDate(f[6], true)) {
                throw new InvalidInputException("A date must look like 2024-09, 2024, PRESENT or EXPECTED 2027-06.");
            }
            String[] bl = bullets.split("\n");
            if (bl.length > ResumeEntry.MAX_BULLETS) {
                throw new InvalidInputException("At most " + ResumeEntry.MAX_BULLETS + " bullet points per entry.");
            }
            for (int k = 0; k < bl.length; k++) {
                limit("A bullet point", bl[k], ResumeEntry.MAX_BULLET_LENGTH);
            }
            ResumeEntry e = ResumeEntry.create(kind, s.getId(), limit("Name", f[1], 120), limit("Field", f[2], 300),
                limit("Field", f[3], 120), limit("Field", f[4], 60), f[5], f[6], bullets);
            if (e == null) {
                throw new InvalidInputException("Unknown r\u00e9sum\u00e9 part: " + kind);
            }
            if (!r.addEntry(e)) {
                throw new InvalidInputException("At most " + Resume.MAX_ENTRIES + " entries in one r\u00e9sum\u00e9.");
            }
        }
        int idx = indexOf(s.getId());
        if (idx == -1) {
            if (resumeCount == MAX_RESUMES) {
                throw new ArrayFullException("No more r\u00e9sum\u00e9s can be saved (max " + MAX_RESUMES + ").");
            }
            resumes[resumeCount] = r;
            resumeCount++;
        } else {
            resumes[idx] = r;
        }
        save();
        FileManager.writeText(FileManager.OUTPUT_DIR + "/resume_" + s.getId() + ".txt", r.toPlainText());   // a plain copy
        return r;
    }

    /** Fills missing fields with empty text. */
    private static String[] pad(String[] f, int n) {
        if (f.length >= n) {
            return f;
        }
        String[] out = new String[n];
        for (int i = 0; i < n; i++) {
            out[i] = i < f.length ? f[i] : "";
        }
        return out;
    }

    /** Checks the length of one field. */
    private static String limit(String label, String value, int max) throws InvalidInputException {
        String v = value == null ? "" : value.trim();
        if (v.length() > max) {
            throw new InvalidInputException(label + " is too long (max " + max + " characters).");
        }
        return v;
    }

    public Resume getResume(String studentId) throws NotFoundException {
        int idx = indexOf(studentId);
        if (idx == -1) {
            throw new NotFoundException("You have not saved a r\u00e9sum\u00e9 yet.");
        }
        return resumes[idx];
    }

    /** Deletes the student's own resume. */
    public void deleteResume(Student s) throws NotFoundException, exception.SaveFailedException {
        int idx = indexOf(s.getId());
        if (idx == -1) {
            throw new NotFoundException("You have not saved a r\u00e9sum\u00e9 yet.");
        }
        for (int i = idx; i < resumeCount - 1; i++) {
            resumes[i] = resumes[i + 1];
        }
        resumes[resumeCount - 1] = null;
        resumeCount--;
        save();
    }

    public int getResumeCount() {
        return resumeCount;
    }
}
