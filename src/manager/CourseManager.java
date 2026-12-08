package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.ScheduleConflictException;
import exception.UnauthorizedException;
import java.time.LocalDateTime;
import model.Assignment;
import model.ClassSession;
import model.Course;
import model.Student;
import util.FileManager;
import util.TextUtil;

/**
 * Spectrum part, three plain arrays with their own counters:
 *   Course[]       - the courses a student takes (code + name)
 *   ClassSession[] - their weekly class timetable (day, time, location, online/offline)
 *   Assignment[]   - assignments and deadlines
 * A student only sees their own. Data can be typed in, or imported from text / data/spectrum_import.txt.
 */
public class CourseManager {
    private static final int MAX_COURSES = 300;
    private static final int MAX_CLASSES = 1000;
    private static final int MAX_ASSIGNMENTS = 1000;
    /** The class reminder starts this many minutes before a class. */
    public static final int REMIND_BEFORE_MINUTES = 15;

    private Course[] courses = new Course[MAX_COURSES];
    private int courseCount = 0;
    private ClassSession[] classes = new ClassSession[MAX_CLASSES];
    private int classCount = 0;
    private int nextClassNumber = 1;
    private Assignment[] assignments = new Assignment[MAX_ASSIGNMENTS];
    private int assignmentCount = 0;
    private int nextNumber = 1;

    // ---------- file I/O ----------

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        courseCount = 0;
        String[] lines = FileManager.readLines(FileManager.COURSES_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 3 || courseCount == MAX_COURSES) {
                continue;
            }
            courses[courseCount] = new Course(f[0], f[1], f[2]);
            if (f.length >= 5) {                                   // lines without attendance still load
                try {
                    int a = parseCount("Classes attended", f[3]);
                    int t = parseCount("Classes held", f[4]);
                    if (t > 0 && a <= t) {                 // older totals are changed to "out of 13"
                        courses[courseCount].setAttendance(a * Course.TOTAL_CLASSES / t);
                    }
                } catch (InvalidInputException e) {
                    System.out.println("[CourseManager] Ignored broken attendance numbers in courses.txt");
                }
            }
            courseCount++;
        }
        classCount = 0;
        nextClassNumber = 1;
        lines = FileManager.readLines(FileManager.CLASSES_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 9 || classCount == MAX_CLASSES || ClassSession.dayIndex(f[4]) == -1
                    || !validTime(f[5]) || !validTime(f[6])) {
                continue;
            }
            classes[classCount] = new ClassSession(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8]);
            classCount++;
            try {
                int n = Integer.parseInt(f[0].substring(1));
                if (n >= nextClassNumber) {
                    nextClassNumber = n + 1;
                }
            } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
                // unusual ID: ignore
            }
        }
        assignmentCount = 0;
        nextNumber = 1;
        lines = FileManager.readLines(FileManager.ASSIGNMENTS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 6 || assignmentCount == MAX_ASSIGNMENTS) {
                continue;
            }
            try {
                TextUtil.parseDate(f[4]);                          // skip lines with a broken date
                assignments[assignmentCount] = new Assignment(f[0], f[1], f[2], f[3], f[4], f[5].equals("DONE"));
                assignmentCount++;
                int n = Integer.parseInt(f[0].substring(1));
                if (n >= nextNumber) {
                    nextNumber = n + 1;
                }
            } catch (InvalidInputException | NumberFormatException | StringIndexOutOfBoundsException e) {
                System.out.println("[CourseManager] Skipped a broken line in assignments.txt");
            }
        }
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[courseCount];
        for (int i = 0; i < courseCount; i++) {
            lines[i] = courses[i].toFileLine();
        }
        FileManager.writeLines(FileManager.COURSES_FILE, lines, courseCount);

        lines = new String[classCount];
        for (int i = 0; i < classCount; i++) {
            lines[i] = classes[i].toFileLine();
        }
        FileManager.writeLines(FileManager.CLASSES_FILE, lines, classCount);

        lines = new String[assignmentCount];
        for (int i = 0; i < assignmentCount; i++) {
            lines[i] = assignments[i].toFileLine();
        }
        FileManager.writeLines(FileManager.ASSIGNMENTS_FILE, lines, assignmentCount);
    }

    // ---------- courses ----------

    /** Position of this student's course, or -1. */
    private int indexOfCourse(String studentId, String code) {
        for (int i = 0; i < courseCount; i++) {
            if (courses[i].getStudentId().equals(studentId) && courses[i].getCode().equalsIgnoreCase(code.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Checks a course code and returns it in capital letters. */
    private static String checkCode(String code) throws InvalidInputException {
        String c = TextUtil.requireText("Course code", code, 10).toUpperCase();
        if (!TextUtil.isAlphanumeric(c)) {
            throw new InvalidInputException("Course code must be letters and digits only, e.g. WIX1002.");
        }
        return c;
    }

    /** Adds a course (code + name). The weekly class times are added with addClass. */
    public Course addCourse(Student s, String code, String name) throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        String c = checkCode(code);
        String n = TextUtil.requireText("Course name", name, 80);
        if (indexOfCourse(s.getId(), c) != -1) {
            throw new InvalidInputException("You already added " + c + ".");
        }
        if (courseCount == MAX_COURSES) {
            throw new ArrayFullException("No more courses can be added (max " + MAX_COURSES + ").");
        }
        Course course = new Course(s.getId(), c, n);
        courses[courseCount] = course;
        courseCount++;
        save();
        return course;
    }

    /** Reads a whole number 0-200. */
    private static int parseCount(String label, String text) throws InvalidInputException {
        try {
            int n = Integer.parseInt(text == null ? "" : text.trim());
            if (n >= 0 && n <= 200) {
                return n;
            }
        } catch (NumberFormatException e) {
            // same message below
        }
        throw new InvalidInputException(label + " must be a whole number from 0 to " + Course.TOTAL_CLASSES + ".");
    }

    /** Saves how many of the 13 classes the student attended. */
    public void setAttendance(Student s, String code, String attended)
            throws NotFoundException, InvalidInputException, exception.SaveFailedException {
        int idx = indexOfCourse(s.getId(), code == null ? "" : code);
        if (idx == -1) {
            throw new NotFoundException("You have no course " + code + ".");
        }
        int a = parseCount("Classes attended", attended);
        if (a > Course.TOTAL_CLASSES) {
            throw new InvalidInputException("Classes attended cannot be more than " + Course.TOTAL_CLASSES + ".");
        }
        courses[idx].setAttendance(a);
        save();
    }

    /** This student's courses with attendance below 80%. */
    public Course[] getLowAttendance(String studentId) {
        Course[] all = getCoursesFor(studentId);
        Course[] tmp = new Course[all.length];
        int n = 0;
        for (int i = 0; i < all.length; i++) {
            if (all[i].isAttendanceLow()) {
                tmp[n] = all[i];
                n++;
            }
        }
        Course[] result = new Course[n];
        for (int i = 0; i < n; i++) {
            result[i] = tmp[i];
        }
        return result;
    }

    /** The name of one of this student's courses, or the code itself if it is unknown. */
    public String courseName(String studentId, String code) {
        int idx = indexOfCourse(studentId, code);
        return idx == -1 ? code : courses[idx].getName();
    }

    /** Deletes a course with all of this student's classes and assignments for it. */
    public void deleteCourse(Student s, String code) throws NotFoundException, exception.SaveFailedException {
        int idx = indexOfCourse(s.getId(), code == null ? "" : code);
        if (idx == -1) {
            throw new NotFoundException("You have no course " + code + ".");
        }
        String c = courses[idx].getCode();
        for (int i = idx; i < courseCount - 1; i++) {
            courses[i] = courses[i + 1];
        }
        courses[courseCount - 1] = null;
        courseCount--;
        for (int i = classCount - 1; i >= 0; i--) {
            if (classes[i].getStudentId().equals(s.getId()) && classes[i].getCourseCode().equals(c)) {
                removeClassAt(i);
            }
        }
        for (int i = assignmentCount - 1; i >= 0; i--) {
            if (assignments[i].getStudentId().equals(s.getId()) && assignments[i].getCourseCode().equals(c)) {
                removeAssignmentAt(i);
            }
        }
        save();
    }

    public Course[] getCoursesFor(String studentId) {
        int n = 0;
        for (int i = 0; i < courseCount; i++) {
            if (courses[i].getStudentId().equals(studentId)) {
                n++;
            }
        }
        Course[] result = new Course[n];
        int k = 0;
        for (int i = 0; i < courseCount; i++) {
            if (courses[i].getStudentId().equals(studentId)) {
                result[k] = courses[i];
                k++;
            }
        }
        return result;
    }

    // ---------- weekly class timetable ----------

    /** True for a time written as HH:mm. */
    private static boolean validTime(String t) {
        if (t == null || t.length() != 5 || t.charAt(2) != ':') {
            return false;
        }
        try {
            int h = Integer.parseInt(t.substring(0, 2));
            int m = Integer.parseInt(t.substring(3, 5));
            return h >= 0 && h <= 23 && m >= 0 && m <= 59;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Adds one weekly class. If the course is new it is added first (then 'name' is required).
     * Rules: day MON..SUN, times HH:mm between 07:00 and 23:00 with end after start,
     * a location for offline classes, and no overlap with another of the student's classes
     * (two classes cannot happen at the same time -> ScheduleConflictException).
     * Overlaps with other calendar activities ARE allowed; the Calendar marks them with "!".
     */
    public ClassSession addClass(Student s, String code, String name, String type, String day, String start,
                                 String end, String location, String mode)
            throws InvalidInputException, ScheduleConflictException, ArrayFullException, exception.SaveFailedException {
        String c = checkCode(code);
        String t = type == null ? "" : type.trim().toUpperCase();
        if (!TextUtil.listContains(ClassSession.TYPES, t)) {
            throw new InvalidInputException("Class type must be Lecture, Tutorial, Lab or Other.");
        }
        String d = day == null ? "" : day.trim().toUpperCase();
        if (ClassSession.dayIndex(d) == -1) {
            throw new InvalidInputException("Day must be MON, TUE, WED, THU, FRI, SAT or SUN.");
        }
        if (!validTime(start) || !validTime(end)) {
            throw new InvalidInputException("Time must look like 10:00 (24-hour clock).");
        }
        int sm = model.CalendarEntry.minutes(start), em = model.CalendarEntry.minutes(end);
        if (em <= sm) {
            throw new InvalidInputException("End time must be after start time.");
        }
        if (sm < 7 * 60 || em > 23 * 60) {
            throw new InvalidInputException("Classes must be between 07:00 and 23:00.");
        }
        String m = "ONLINE".equalsIgnoreCase(mode) ? "ONLINE" : "OFFLINE";
        String loc = TextUtil.optionalText("Location", location, 60);
        if (m.equals("OFFLINE") && loc.isEmpty()) {
            throw new InvalidInputException("Please enter the location of an offline class, e.g. DK1, FSKTM.");
        }
        for (int i = 0; i < classCount; i++) {
            if (classes[i].getStudentId().equals(s.getId()) && classes[i].overlaps(d, sm, em)) {
                throw new ScheduleConflictException("This class overlaps your " + classes[i].getCourseCode() + " "
                    + classes[i].getTypeLabel() + " on " + d + " " + classes[i].getStart() + "\u2013" + classes[i].getEnd() + ".");
            }
        }
        if (classCount == MAX_CLASSES) {
            throw new ArrayFullException("No more classes can be added (max " + MAX_CLASSES + ").");
        }
        if (indexOfCourse(s.getId(), c) == -1) {
            if (TextUtil.isBlank(name)) {
                throw new InvalidInputException("New course " + c + ": please enter the course name too.");
            }
            addCourse(s, c, name);
        }
        ClassSession cs = new ClassSession(String.format("K%04d", nextClassNumber), s.getId(), c, t, d,
            start, end, loc, m);
        nextClassNumber++;
        classes[classCount] = cs;
        classCount++;
        save();
        return cs;
    }

    /** Position of a class, or -1. */
    private int indexOfClassId(String id) {
        for (int i = 0; i < classCount; i++) {
            if (classes[i].getId().equalsIgnoreCase(id == null ? "" : id.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Deletes one of the student's own classes. */
    public void deleteClass(Student s, String id) throws NotFoundException, UnauthorizedException, exception.SaveFailedException {
        int idx = indexOfClassId(id);
        if (idx == -1) {
            throw new NotFoundException("No class with ID " + id + ".");
        }
        if (!classes[idx].getStudentId().equals(s.getId())) {
            throw new UnauthorizedException("That class belongs to another student.");
        }
        removeClassAt(idx);
        save();
    }

    /** Removes a class and moves the later ones left. */
    private void removeClassAt(int idx) {
        for (int i = idx; i < classCount - 1; i++) {
            classes[i] = classes[i + 1];
        }
        classes[classCount - 1] = null;
        classCount--;
    }

    /** This student's weekly classes, Monday first, then by start time (insertion sort). */
    public ClassSession[] getClassesFor(String studentId) {
        int n = 0;
        for (int i = 0; i < classCount; i++) {
            if (classes[i].getStudentId().equals(studentId)) {
                n++;
            }
        }
        ClassSession[] result = new ClassSession[n];
        int k = 0;
        for (int i = 0; i < classCount; i++) {
            if (classes[i].getStudentId().equals(studentId)) {
                result[k] = classes[i];
                k++;
            }
        }
        for (int i = 1; i < result.length; i++) {
            ClassSession cur = result[i];
            int j = i - 1;
            while (j >= 0 && sortKey(result[j]) > sortKey(cur)) {
                result[j + 1] = result[j];
                j--;
            }
            result[j + 1] = cur;
        }
        return result;
    }

    /** Number used to sort classes by day and start time. */
    private static int sortKey(ClassSession c) {
        return c.getDayIndex() * 24 * 60 + c.getStartMinutes();
    }

    /**
     * The class reminder: the class that starts within the next 15 minutes, or is running now.
     * Returns null when there is none. (Used for "time to go to class / sign attendance".)
     */
    public ClassSession getClassReminder(String studentId, LocalDateTime now) {
        int today = now.getDayOfWeek().getValue() - 1;
        int min = now.getHour() * 60 + now.getMinute();
        ClassSession best = null;
        for (int i = 0; i < classCount; i++) {
            ClassSession c = classes[i];
            if (!c.getStudentId().equals(studentId) || c.getDayIndex() != today) {
                continue;
            }
            boolean soon = min >= c.getStartMinutes() - REMIND_BEFORE_MINUTES && min < c.getEndMinutes();
            if (soon && (best == null || c.getStartMinutes() < best.getStartMinutes())) {
                best = c;
            }
        }
        return best;
    }

    // ---------- assignments ----------

    /** Position of a deadline with this title, or -1. */
    private int indexOfAssignment(String studentId, String code, String title) {
        for (int i = 0; i < assignmentCount; i++) {
            if (assignments[i].getStudentId().equals(studentId)
                    && assignments[i].getCourseCode().equalsIgnoreCase(code.trim())
                    && assignments[i].getTitle().equalsIgnoreCase(title.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** Position of a deadline ID, or -1. */
    private int indexOfAssignmentId(String id) {
        for (int i = 0; i < assignmentCount; i++) {
            if (assignments[i].getId().equalsIgnoreCase(id.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** The course must exist first. dueDate must be YYYY-MM-DD. */
    public Assignment addAssignment(Student s, String courseCode, String title, String dueDate)
            throws InvalidInputException, NotFoundException, ArrayFullException, exception.SaveFailedException {
        int cIdx = indexOfCourse(s.getId(), courseCode == null ? "" : courseCode);
        if (cIdx == -1) {
            throw new NotFoundException("Add the course " + courseCode + " first.");
        }
        String t = TextUtil.requireText("Assignment title", title, 80);
        String due = TextUtil.parseDate(dueDate).toString();
        String code = courses[cIdx].getCode();
        if (indexOfAssignment(s.getId(), code, t) != -1) {
            throw new InvalidInputException("You already have \"" + t + "\" for " + code + ".");
        }
        if (assignmentCount == MAX_ASSIGNMENTS) {
            throw new ArrayFullException("No more assignments can be added (max " + MAX_ASSIGNMENTS + ").");
        }
        Assignment a = new Assignment(String.format("A%04d", nextNumber), s.getId(), code, t, due, false);
        nextNumber++;
        assignments[assignmentCount] = a;
        assignmentCount++;
        save();
        return a;
    }

    /** The deadline if it belongs to this student, otherwise an exception. */
    private Assignment findOwnAssignment(Student s, String id) throws NotFoundException, UnauthorizedException {
        int idx = indexOfAssignmentId(id);
        if (idx == -1) {
            throw new NotFoundException("No assignment with ID " + id + ".");
        }
        if (!assignments[idx].getStudentId().equals(s.getId())) {
            throw new UnauthorizedException("That assignment belongs to another student.");
        }
        return assignments[idx];
    }

    /** Marks one of the student's own deadlines as done. */
    public void markAssignmentDone(Student s, String id) throws NotFoundException, UnauthorizedException, exception.SaveFailedException {
        findOwnAssignment(s, id).markDone();
        save();
    }

    /** Deletes one of the student's own deadlines. */
    public void deleteAssignment(Student s, String id) throws NotFoundException, UnauthorizedException, exception.SaveFailedException {
        findOwnAssignment(s, id);
        removeAssignmentAt(indexOfAssignmentId(id));
        save();
    }

    /** Removes a deadline and moves the later ones left. */
    private void removeAssignmentAt(int idx) {
        for (int i = idx; i < assignmentCount - 1; i++) {
            assignments[i] = assignments[i + 1];
        }
        assignments[assignmentCount - 1] = null;
        assignmentCount--;
    }

    /** This student's assignments, earliest deadline first. */
    public Assignment[] getAssignmentsFor(String studentId, boolean includeDone) {
        int n = 0;
        for (int i = 0; i < assignmentCount; i++) {
            if (assignments[i].getStudentId().equals(studentId) && (includeDone || !assignments[i].isDone())) {
                n++;
            }
        }
        Assignment[] result = new Assignment[n];
        int k = 0;
        for (int i = 0; i < assignmentCount; i++) {
            if (assignments[i].getStudentId().equals(studentId) && (includeDone || !assignments[i].isDone())) {
                result[k] = assignments[i];
                k++;
            }
        }
        sortByDueDate(result);
        return result;
    }

    /** Unfinished assignments that are overdue or due within 'days' days. */
    public Assignment[] getUpcoming(String studentId, int days) {
        Assignment[] open = getAssignmentsFor(studentId, false);
        int n = 0;
        for (int i = 0; i < open.length; i++) {
            if (open[i].daysLeft() <= days) {
                n++;
            }
        }
        Assignment[] result = new Assignment[n];
        int k = 0;
        for (int i = 0; i < open.length; i++) {
            if (open[i].daysLeft() <= days) {
                result[k] = open[i];
                k++;
            }
        }
        return result;
    }

    /** Selection sort by due date (YYYY-MM-DD strings compare like dates). */
    private void sortByDueDate(Assignment[] arr) {
        for (int i = 0; i < arr.length - 1; i++) {
            int min = i;
            for (int j = i + 1; j < arr.length; j++) {
                if (arr[j].getDueDate().compareTo(arr[min].getDueDate()) < 0) {
                    min = j;
                }
            }
            Assignment tmp = arr[i];
            arr[i] = arr[min];
            arr[min] = tmp;
        }
    }

    // ---------- Spectrum import (fallback when there is no Spectrum token) ----------

    /**
     * Reads lines like  WIX1002|Fundamentals of Programming|Assignment 1|2026-12-05|10/12
     * See importLines for the line formats (classes, assignments).
     * New courses, classes and assignments are added.
     * Bad lines are skipped and counted, so one mistake does not stop the import.
     */
    public String importFromFile(Student s, String path) throws NotFoundException, exception.SaveFailedException {
        if (!FileManager.exists(path)) {
            throw new NotFoundException("Import file not found: " + path);
        }
        return importLines(s, FileManager.readLines(path));
    }

    /**
     * Import from text pasted on the web page. Two formats are understood:
     *  1. Spectrum (Moodle) calendar export (iCal, starts with BEGIN:VCALENDAR):
     *     each BEGIN:VEVENT ... END:VEVENT gives SUMMARY (title), DTSTART (date)
     *     and CATEGORIES (course); the course code like WIA1002 is taken from them.
     *  2. Our own lines (see importLines): classes and assignments
     */
    public String importFromText(Student s, String text) throws InvalidInputException, exception.SaveFailedException {
        if (TextUtil.isBlank(text)) {
            throw new InvalidInputException("Paste your Spectrum calendar export or course lines first.");
        }
        String[] raw = text.replace("\r", "").split("\n");
        if (text.contains("BEGIN:VEVENT")) {
            return importIcs(s, raw);
        }
        int n = 0;
        for (int i = 0; i < raw.length; i++) {
            if (!raw[i].trim().isEmpty() && !raw[i].startsWith("#")) {
                n++;
            }
        }
        String[] lines = new String[n];
        int k = 0;
        for (int i = 0; i < raw.length; i++) {
            if (!raw[i].trim().isEmpty() && !raw[i].startsWith("#")) {
                lines[k] = raw[i].trim();
                k++;
            }
        }
        return importLines(s, lines);
    }

    /** Reads an iCal export with String methods only. */
    private String importIcs(Student s, String[] raw)
            throws exception.SaveFailedException {
        // iCal "folds" long lines: a line starting with a space continues the previous one
        String[] lines = new String[raw.length];
        int n = 0;
        for (int i = 0; i < raw.length; i++) {
            if (raw[i].startsWith(" ") && n > 0) {
                lines[n - 1] += raw[i].substring(1);
            } else {
                lines[n] = raw[i];
                n++;
            }
        }
        int newCourses = 0, newAssignments = 0, skipped = 0;
        String summary = "", start = "", category = "";
        for (int i = 0; i < n; i++) {
            String line = lines[i];
            if (line.startsWith("BEGIN:VEVENT")) {
                summary = ""; start = ""; category = "";
            } else if (line.startsWith("SUMMARY")) {
                summary = line.substring(line.indexOf(':') + 1).replace("\\,", ",").trim();
            } else if (line.startsWith("DTSTART")) {
                start = line.substring(line.indexOf(':') + 1).trim();
            } else if (line.startsWith("CATEGORIES")) {
                category = line.substring(line.indexOf(':') + 1).replace("\\,", ",").trim();
            } else if (line.startsWith("END:VEVENT")) {
                try {
                    String code = findCourseCode(category + " " + summary);
                    if (code == null || start.length() < 8) {
                        throw new InvalidInputException("No course code or date");
                    }
                    String date = start.substring(0, 4) + "-" + start.substring(4, 6) + "-" + start.substring(6, 8);
                    String title = summary.replace(" is due", "").replace(" closes", "").trim();
                    if (indexOfCourse(s.getId(), code) == -1) {
                        String name = category.isEmpty() ? code : category;
                        addCourse(s, code, name.length() > 80 ? name.substring(0, 80) : name);
                        newCourses++;
                    }
                    if (indexOfAssignment(s.getId(), code, title) == -1) {
                        addAssignment(s, code, title.length() > 80 ? title.substring(0, 80) : title, date);
                        newAssignments++;
                    }
                } catch (InvalidInputException | ArrayFullException | NotFoundException e) {
                    skipped++;
                }
            }
        }
        return "Imported " + newCourses + " new course(s) and " + newAssignments
            + " new assignment(s). Skipped " + skipped + " event(s) without a course code. Class times are not in the export \u2013 please add your timetable.";
    }

    /** First word that looks like a UM course code: 3 letters + 4 digits, e.g. WIA1002. */
    private static String findCourseCode(String text) {
        String t = text.toUpperCase();
        for (int i = 0; i + 7 <= t.length(); i++) {
            boolean ok = true;
            for (int j = 0; j < 3 && ok; j++) {
                ok = Character.isLetter(t.charAt(i + j));
            }
            for (int j = 3; j < 7 && ok; j++) {
                ok = Character.isDigit(t.charAt(i + j));
            }
            boolean startOk = i == 0 || !Character.isLetterOrDigit(t.charAt(i - 1));
            boolean endOk = i + 7 == t.length() || !Character.isLetterOrDigit(t.charAt(i + 7));
            if (ok && startOk && endOk) {
                return t.substring(i, i + 7);
            }
        }
        return null;
    }

    /**
     * Our own text lines, one per line. Two kinds are understood:
     *   class:      code|course name|type|day|start|end|location|ONLINE/OFFLINE
     *               e.g. WIX1002|Fundamentals of Programming|Lecture|MON|10:00|12:00|DK1|OFFLINE
     *   assignment: code|course name|assignment title|YYYY-MM-DD
     *   course only: code|course name
     * A line is a class line when its 4th field is a day (MON..SUN).
     */
    private String importLines(Student s, String[] lines)
            throws exception.SaveFailedException {
        int newCourses = 0;
        int newClasses = 0;
        int newAssignments = 0;
        int skipped = 0;
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            try {
                if (f.length < 2) {
                    throw new InvalidInputException("Line needs at least code|name");
                }
                if (indexOfCourse(s.getId(), f[0]) == -1) {
                    addCourse(s, f[0], f[1]);
                    newCourses++;
                }
                if (f.length >= 6 && ClassSession.dayIndex(f[3]) != -1) {
                    addClass(s, f[0], f[1], f[2], f[3], f[4], f[5], f.length > 6 ? f[6] : "",
                        f.length > 7 ? f[7] : "OFFLINE");
                    newClasses++;
                } else if (f.length >= 4 && !TextUtil.isBlank(f[2])
                        && indexOfAssignment(s.getId(), f[0], f[2]) == -1) {
                    addAssignment(s, f[0], f[2], f[3]);
                    newAssignments++;
                }
            } catch (InvalidInputException | ArrayFullException | NotFoundException | ScheduleConflictException e) {
                skipped++;
            }
        }
        return "Imported " + newCourses + " new course(s), " + newClasses + " class(es) and " + newAssignments
            + " new assignment(s). Skipped " + skipped + " bad or overlapping line(s).";
    }

    public int getCourseCount() {
        return courseCount;
    }

    public int getClassCount() {
        return classCount;
    }

    public int getAssignmentCount() {
        return assignmentCount;
    }
}
