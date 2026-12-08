package model;

import java.time.LocalDate;
import util.JsonBuilder;
import util.TextUtil;

/**
 * Abstract parent of everything shown in the Calendar (inheritance hierarchy #3).
 *   PersonalActivity - added by the student, can repeat weekly, PUBLIC or BUSY.
 *   TeamActivity     - added automatically when a team is confirmed.
 *   DeadlineEntry    - made on the fly from Spectrum assignments, never saved.
 *   GoogleActivity   - imported from the student's Google Calendar (.ics).
 *   ClassEntry       - made on the fly from the weekly class timetable (classes.txt), never saved.
 * The subclasses override getType(), canEdit(), isSaved(), getTitleFor() and copyForDate().
 *
 * calendar.txt: id|ownerId|PERSONAL/TEAM/GOOGLE|title|date|start|end|PUBLIC/BUSY|teamId|NONE/WEEKLY|repeatUntil
 */
public abstract class CalendarEntry {
    protected String id;
    protected String ownerId;
    protected String title;
    protected String date;          // YYYY-MM-DD (first day if it repeats)
    protected String start;         // HH:mm
    protected String end;           // HH:mm
    protected String visibility;    // PUBLIC or BUSY
    protected String teamId;
    protected String repeat;        // NONE or WEEKLY
    protected String repeatUntil;   // YYYY-MM-DD or ""
    protected String overlapNote = "";   // set on the copies of one shown week, e.g. "Lab 13:00-15:00"; never saved

    public CalendarEntry(String id, String ownerId, String title, String date, String start, String end,
                         String visibility, String teamId, String repeat, String repeatUntil) {
        this.id = id;
        this.ownerId = ownerId;
        this.title = title;
        this.date = date;
        this.start = start;
        this.end = end;
        this.visibility = visibility;
        this.teamId = teamId;
        this.repeat = repeat;
        this.repeatUntil = repeatUntil;
    }

    /** PERSONAL, TEAM or DEADLINE. */
    public abstract String getType();

    /** Can this user change or delete the entry from the Calendar page? */
    public abstract boolean canEdit(User user);

    /** Is it stored in calendar.txt? (Deadlines come from assignments.txt instead.) */
    public abstract boolean isSaved();

    /** A copy placed on another day (used to show weekly repeats). */
    public abstract CalendarEntry copyForDate(String newDate);

    /** What another person may see: the owner sees the title, others see it only if PUBLIC. */
    public String getTitleFor(String viewerId) {
        if (ownerId.equals(viewerId) || visibility.equals("PUBLIC")) {
            return title;
        }
        return "Busy";
    }

    /** True if this entry happens on that day (checks weekly repeats too). */
    public boolean occursOn(LocalDate day) {
        LocalDate first = LocalDate.parse(date);
        if (day.equals(first)) {
            return true;
        }
        if (!repeat.equals("WEEKLY") || day.isBefore(first)) {
            return false;
        }
        if (!TextUtil.isBlank(repeatUntil) && day.isAfter(LocalDate.parse(repeatUntil))) {
            return false;
        }
        return day.getDayOfWeek() == first.getDayOfWeek();
    }

    /** "18:30" -> 1110 minutes after midnight. */
    public static int minutes(String hhmm) {
        return Integer.parseInt(hhmm.substring(0, 2)) * 60 + Integer.parseInt(hhmm.substring(3, 5));
    }

    public int getStartMinutes() { return minutes(start); }
    public int getEndMinutes() { return minutes(end); }

    /** All-day events are stored as 00:00-23:59 and never count as an overlap. */
    public boolean isAllDay() {
        return start.equals("00:00") && end.equals("23:59");
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, ownerId, getType(), title, date, start, end, visibility, teamId, repeat, repeatUntil);
    }

    /** What this viewer may see (a busy entry of someone else has no title). */
    public String toJsonFor(User viewer) {
        return new JsonBuilder().put("id", id).put("type", getType()).put("title", getTitleFor(viewer.getId()))
            .put("date", date).put("start", start).put("end", end).put("visibility", visibility)
            .put("teamId", teamId).put("repeat", repeat).put("repeatUntil", repeatUntil)
            .put("canEdit", canEdit(viewer)).put("allDay", isAllDay()).put("overlap", overlapNote).toString();
    }

    /** Remembers what this (shown) entry overlaps with; the Calendar draws a small "!" for it. */
    public void setOverlapNote(String note) { this.overlapNote = note; }
    public String getOverlapNote() { return overlapNote; }

    public String getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getTitle() { return title; }
    public String getDate() { return date; }
    public String getStart() { return start; }
    public String getEnd() { return end; }
    public String getVisibility() { return visibility; }
    public String getTeamId() { return teamId; }
    public String getRepeat() { return repeat; }
    public String getRepeatUntil() { return repeatUntil; }

    /** Replaces the changeable fields after they were checked. */
    public void update(String title, String date, String start, String end, String visibility,
                       String repeat, String repeatUntil) {
        this.title = title;
        this.date = date;
        this.start = start;
        this.end = end;
        this.visibility = visibility;
        this.repeat = repeat;
        this.repeatUntil = repeatUntil;
    }
}
