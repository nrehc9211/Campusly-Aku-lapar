package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import java.time.LocalDate;
import model.Assignment;
import model.CalendarEntry;
import model.ClassEntry;
import model.ClassSession;
import model.DeadlineEntry;
import model.GoogleActivity;
import model.PersonalActivity;
import model.TeamActivity;
import model.User;
import util.FileManager;
import util.IcsReader;
import util.TextUtil;

/**
 * Calendar entries (CalendarEntry[] + counter, calendar.txt).
 * One array holds PersonalActivity and TeamActivity objects together (polymorphism);
 * DeadlineEntry and ClassEntry objects are made from Spectrum data when a week is shown.
 * Overlapping entries are allowed (a student may really have two things at once);
 * getWeek marks them so the Calendar can show a small "!".
 */
public class CalendarManager {
    private static final int MAX_ENTRIES = 5000;

    private final CourseManager courses;
    private CalendarEntry[] entries = new CalendarEntry[MAX_ENTRIES];
    private int entryCount = 0;
    private int nextNumber = 1;

    public CalendarManager(CourseManager courses) {
        this.courses = courses;
    }

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        entryCount = 0;
        nextNumber = 1;
        String[] lines = FileManager.readLines(FileManager.CALENDAR_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 11 || entryCount == MAX_ENTRIES) {
                continue;
            }
            CalendarEntry e;
            if (f[2].equals("TEAM")) {
                e = new TeamActivity(f[0], f[1], f[3], f[4], f[5], f[6], f[8]);
            } else if (f[2].equals("GOOGLE")) {
                e = new GoogleActivity(f[0], f[1], f[3], f[4], f[5], f[6]);
            } else {
                e = new PersonalActivity(f[0], f[1], f[3], f[4], f[5], f[6], f[7], f[9], f[10]);
            }
            entries[entryCount] = e;
            entryCount++;
            try {
                int n = Integer.parseInt(f[0].substring(1));
                if (n >= nextNumber) {
                    nextNumber = n + 1;
                }
            } catch (NumberFormatException | StringIndexOutOfBoundsException ex) {
                // unusual ID: ignore
            }
        }
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[entryCount];
        for (int i = 0; i < entryCount; i++) {
            lines[i] = entries[i].toFileLine();
        }
        FileManager.writeLines(FileManager.CALENDAR_FILE, lines, entryCount);
    }

    /** The next free ID, e.g. the number after the highest one. */
    private String newId() {
        String id = String.format("C%04d", nextNumber);
        nextNumber++;
        return id;
    }

    /** Checks HH:mm format, 06:00-24:00 range and end after start. */
    private static void checkTimes(String start, String end) throws InvalidInputException {
        if (!validTime(start) || !validTime(end)) {
            throw new InvalidInputException("Time must look like 18:30 (24-hour clock).");
        }
        if (CalendarEntry.minutes(end) <= CalendarEntry.minutes(start)) {
            throw new InvalidInputException("End time must be after start time.");
        }
    }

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
     * Finds a saved entry of this owner that overlaps the new time on any day it occurs.
     * Repeats are checked for the next 16 weeks (one semester).
     */
    private CalendarEntry findConflict(String ownerId, String ignoreId, String date, String start, String end,
                                       String repeat, String repeatUntil) {
        PersonalActivity probe = new PersonalActivity("probe", ownerId, "", date, start, end, "BUSY", repeat, repeatUntil);
        int s = CalendarEntry.minutes(start), e = CalendarEntry.minutes(end);
        LocalDate first = LocalDate.parse(date);
        int days = repeat.equals("WEEKLY") ? 16 * 7 : 1;
        for (int d = 0; d < days; d++) {
            LocalDate day = first.plusDays(d);
            if (!probe.occursOn(day)) {
                continue;
            }
            for (int i = 0; i < entryCount; i++) {
                CalendarEntry c = entries[i];
                if (!c.getOwnerId().equals(ownerId) || c.getId().equals(ignoreId) || !c.occursOn(day) || c.isAllDay()) {
                    continue;
                }
                if (s < c.getEndMinutes() && c.getStartMinutes() < e) {
                    return c;
                }
            }
            ClassSession[] cls = courses.getClassesFor(ownerId);
            for (int i = 0; i < cls.length; i++) {
                if (cls[i].occursOn(day) && s < cls[i].getEndMinutes() && cls[i].getStartMinutes() < e) {
                    return new ClassEntry(cls[i], "", day.toString());
                }
            }
        }
        return null;
    }

    private String lastOverlap = "";

    /** What the last added / edited activity overlaps, e.g. "WIX1002 Lecture - DK1 10:00-12:00", or "". */
    public String getLastOverlap() {
        return lastOverlap;
    }

    /** Title and time of an entry, for overlap notes. */
    private static String describe(CalendarEntry c) {
        return c == null ? "" : c.getTitle() + " " + c.getStart() + "\u2013" + c.getEnd();
    }

    /** Checks every field of an activity and returns the cleaned values. */
    private String[] checkActivity(String title, String date, String start, String end, String visibility,
                                   String repeat, String repeatUntil) throws InvalidInputException {
        String t = TextUtil.requireText("Title", title, 60);
        String d = TextUtil.parseDate(date).toString();
        checkTimes(start, end);
        String vis = "PUBLIC".equalsIgnoreCase(visibility) ? "PUBLIC" : "BUSY";
        String rep = "WEEKLY".equalsIgnoreCase(repeat) ? "WEEKLY" : "NONE";
        String until = "";
        if (rep.equals("WEEKLY") && !TextUtil.isBlank(repeatUntil)) {
            LocalDate u = TextUtil.parseDate(repeatUntil);
            if (u.isBefore(LocalDate.parse(d))) {
                throw new InvalidInputException("'Repeat until' must be after the first date.");
            }
            until = u.toString();
        }
        return new String[] { t, d, vis, rep, until };
    }

    /**
     * Adds a personal activity. It is saved even if it overlaps something; the overlap is
     * returned in getLastOverlap() (or "") so the page can warn the student.
     */
    public CalendarEntry addActivity(User owner, String title, String date, String start, String end,
                                     String visibility, String repeat, String repeatUntil)
            throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        String[] v = checkActivity(title, date, start, end, visibility, repeat, repeatUntil);
        lastOverlap = describe(findConflict(owner.getId(), "", v[1], start, end, v[3], v[4]));
        if (entryCount == MAX_ENTRIES) {
            throw new ArrayFullException("The calendar is full (max " + MAX_ENTRIES + " entries).");
        }
        CalendarEntry e = new PersonalActivity(newId(), owner.getId(), v[0], v[1], start, end, v[2], v[3], v[4]);
        entries[entryCount] = e;
        entryCount++;
        save();
        return e;
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String id) {
        for (int i = 0; i < entryCount; i++) {
            if (entries[i].getId().equalsIgnoreCase(id.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** The entry if this user may change it, otherwise an exception (polymorphism: canEdit). */
    private CalendarEntry findEditable(User user, String id) throws NotFoundException, UnauthorizedException {
        int idx = TextUtil.isBlank(id) ? -1 : indexOf(id);
        if (idx == -1) {
            throw new NotFoundException("No calendar entry with ID " + id + ".");
        }
        if (!entries[idx].canEdit(user)) {                 // polymorphism: team events say no
            throw new UnauthorizedException(entries[idx].getType().equals("TEAM")
                ? "Only the team host can edit this event." : "You can only change your own activities.");
        }
        return entries[idx];
    }

    /** Changes one of the user's own activities. */
    public void editActivity(User user, String id, String title, String date, String start, String end,
                             String visibility, String repeat, String repeatUntil)
            throws NotFoundException, UnauthorizedException, InvalidInputException, exception.SaveFailedException {
        CalendarEntry e = findEditable(user, id);
        String[] v = checkActivity(title, date, start, end, visibility, repeat, repeatUntil);
        lastOverlap = describe(findConflict(user.getId(), e.getId(), v[1], start, end, v[3], v[4]));
        e.update(v[0], v[1], start, end, v[2], v[3], v[4]);
        save();
    }

    /** Deletes one of the user's own activities. */
    public void deleteActivity(User user, String id) throws NotFoundException, UnauthorizedException, exception.SaveFailedException {
        CalendarEntry e = findEditable(user, id);
        int idx = indexOf(e.getId());
        for (int i = idx; i < entryCount - 1; i++) {
            entries[i] = entries[i + 1];
        }
        entries[entryCount - 1] = null;
        entryCount--;
        save();
    }

    /**
     * Adds the competition day to a member's calendar when the team is confirmed.
     * It is added even if it overlaps (a busy member must not stop the whole team);
     * the return value says whether it overlapped something.
     */
    /** Free slots left in the calendar array (checked before a team confirm). */
    public int freeSpace() {
        return MAX_ENTRIES - entryCount;
    }

    public boolean addTeamEvent(String ownerId, String title, String date, String start, String end, String teamId)
            throws ArrayFullException, exception.SaveFailedException {
        boolean clash = findConflict(ownerId, "", date, start, end, "NONE", "") != null;
        if (entryCount == MAX_ENTRIES) {
            throw new ArrayFullException("The calendar is full (max " + MAX_ENTRIES + " entries).");
        }
        entries[entryCount] = new TeamActivity(newId(), ownerId, title, date, start, end, teamId);
        entryCount++;
        save();
        return clash;
    }

    /** Removes every Google event of this person (the others move to the front). */
    private void dropGoogle(String ownerId) {
        int n = 0;
        for (int i = 0; i < entryCount; i++) {
            if (!(entries[i] instanceof GoogleActivity && entries[i].getOwnerId().equals(ownerId))) {
                entries[n] = entries[i];
                n++;
            }
        }
        for (int i = n; i < entryCount; i++) {
            entries[i] = null;
        }
        entryCount = n;
    }

    /** Deletes the imported Google events of one person and saves. */
    public synchronized void removeGoogle(String ownerId)
            throws exception.SaveFailedException {
        dropGoogle(ownerId);
        save();
    }

    /** Replaces this person's Google events with the events of the reader. Returns how many there are. */
    public synchronized int replaceGoogle(String ownerId, IcsReader ics) throws ArrayFullException, exception.SaveFailedException {
        int old = 0;
        for (int i = 0; i < entryCount; i++) {
            if (entries[i] instanceof GoogleActivity && entries[i].getOwnerId().equals(ownerId)) {
                old++;
            }
        }
        if (entryCount - old + ics.getCount() > MAX_ENTRIES) {
            throw new ArrayFullException("The calendar is full (max " + MAX_ENTRIES + " entries).");
        }
        dropGoogle(ownerId);
        for (int i = 0; i < ics.getCount(); i++) {
            entries[entryCount] = new GoogleActivity(newId(), ownerId, ics.getTitle(i), ics.getDate(i), ics.getStart(i), ics.getEnd(i));
            entryCount++;
        }
        save();
        return ics.getCount();
    }

    /**
     * Everything one person has in the 7 days from weekStart (Monday), weekly repeats expanded.
     * Deadlines are added only when the viewer is the owner.
     */
    public CalendarEntry[] getWeek(String ownerId, boolean includeDeadlines, LocalDate weekStart) {
        CalendarEntry[] tmp = new CalendarEntry[MAX_ENTRIES];
        int n = 0;
        for (int d = 0; d < 7; d++) {
            LocalDate day = weekStart.plusDays(d);
            for (int i = 0; i < entryCount && n < MAX_ENTRIES; i++) {
                if (entries[i].getOwnerId().equals(ownerId) && entries[i].occursOn(day)) {
                    tmp[n] = entries[i].copyForDate(day.toString());
                    n++;
                }
            }
        }
        ClassSession[] cls = courses.getClassesFor(ownerId);      // the weekly timetable (always busy)
        for (int d = 0; d < 7; d++) {
            LocalDate day = weekStart.plusDays(d);
            for (int i = 0; i < cls.length && n < MAX_ENTRIES; i++) {
                if (cls[i].occursOn(day)) {
                    tmp[n] = new ClassEntry(cls[i], courses.courseName(ownerId, cls[i].getCourseCode()), day.toString());
                    n++;
                }
            }
        }
        if (includeDeadlines) {
            Assignment[] list = courses.getAssignmentsFor(ownerId, false);
            for (int i = 0; i < list.length && n < MAX_ENTRIES; i++) {
                LocalDate due = LocalDate.parse(list[i].getDueDate());
                if (!due.isBefore(weekStart) && due.isBefore(weekStart.plusDays(7))) {
                    tmp[n] = new DeadlineEntry(list[i]);
                    n++;
                }
            }
        }
        CalendarEntry[] result = new CalendarEntry[n];
        for (int i = 0; i < n; i++) {
            result[i] = tmp[i];
        }
        markOverlaps(result);
        return result;
    }

    /**
     * Gives every timed entry that overlaps another one on the same day a note like
     * "Overlaps with Lab 13:00-15:00". Deadlines (no time) are skipped. Two nested loops, no Collections.
     */
    public static int markOverlaps(CalendarEntry[] week) {
        int count = 0;
        for (int i = 0; i < week.length; i++) {
            if (week[i].getType().equals("DEADLINE") || week[i].isAllDay()) {
                continue;
            }
            String note = "";
            for (int j = 0; j < week.length; j++) {
                CalendarEntry o = week[j];
                if (i == j || o.getType().equals("DEADLINE") || o.isAllDay() || !o.getDate().equals(week[i].getDate())) {
                    continue;
                }
                if (week[i].getStartMinutes() < o.getEndMinutes() && o.getStartMinutes() < week[i].getEndMinutes()) {
                    note += (note.isEmpty() ? "Overlaps with " : ", ") + o.getTitle() + " " + o.getStart() + "\u2013" + o.getEnd();
                }
            }
            week[i].setOverlapNote(note);
            if (!note.isEmpty()) {
                count++;
            }
        }
        return count;
    }

    /** Monday of the week that contains this date. */
    public static LocalDate mondayOf(LocalDate d) {
        return d.minusDays(d.getDayOfWeek().getValue() - 1);
    }
}
