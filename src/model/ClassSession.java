package model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import util.JsonBuilder;
import util.TextUtil;

/**
 * One weekly class of a course, e.g. "WIX1002 Lecture, every Monday 10:00-12:00, DK1, offline".
 * The student types these in on the Spectrum page; they repeat every week and are shown in the
 * Calendar as ClassEntry objects.
 * classes.txt: id|studentId|courseCode|type|day|start|end|location|mode
 *   type: LECTURE, TUTORIAL, LAB or OTHER   day: MON..SUN   mode: ONLINE or OFFLINE
 */
public class ClassSession {
    public static final String[] DAYS = { "MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN" };
    public static final String[] TYPES = { "LECTURE", "TUTORIAL", "LAB", "OTHER" };

    private String id;
    private String studentId;
    private String courseCode;
    private String type;
    private String day;
    private String start;   // HH:mm
    private String end;     // HH:mm
    private String location;
    private String mode;

    public ClassSession(String id, String studentId, String courseCode, String type, String day,
                        String start, String end, String location, String mode) {
        this.id = id;
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.type = type;
        this.day = day;
        this.start = start;
        this.end = end;
        this.location = location;
        this.mode = mode;
    }

    /** 0 = Monday ... 6 = Sunday, or -1 if the day text is unknown. */
    public static int dayIndex(String day) {
        for (int i = 0; i < DAYS.length; i++) {
            if (DAYS[i].equalsIgnoreCase(day == null ? "" : day.trim())) {
                return i;
            }
        }
        return -1;
    }

    public int getDayIndex() {
        return dayIndex(day);
    }

    /** True if this class happens on that date (same weekday). */
    public boolean occursOn(LocalDate date) {
        return date.getDayOfWeek() == DayOfWeek.of(getDayIndex() + 1);
    }

    public int getStartMinutes() { return CalendarEntry.minutes(start); }
    public int getEndMinutes() { return CalendarEntry.minutes(end); }

    /** Two classes clash when they are on the same day and their times overlap. */
    public boolean overlaps(String otherDay, int otherStart, int otherEnd) {
        return day.equalsIgnoreCase(otherDay) && getStartMinutes() < otherEnd && otherStart < getEndMinutes();
    }

    /** "Lecture" from "LECTURE". */
    public String getTypeLabel() {
        return type.charAt(0) + type.substring(1).toLowerCase();
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, studentId, courseCode, type, day, start, end, location, mode);
    }

    public String getSummary() {
        return courseCode + " " + getTypeLabel() + " " + day + " " + start + "-" + end
            + (mode.equals("ONLINE") ? " (online)" : " @ " + location);
    }

    public String getId() { return id; }
    public String getStudentId() { return studentId; }
    public String getCourseCode() { return courseCode; }
    public String getType() { return type; }
    public String getDay() { return day; }
    public String getStart() { return start; }
    public String getEnd() { return end; }
    public String getLocation() { return location; }
    public String getMode() { return mode; }

    /** The data the web page needs, as JSON text. */
    public String toJson(String courseName) {
        return new JsonBuilder().put("id", id).put("code", courseCode).put("name", courseName).put("type", type)
            .put("typeLabel", getTypeLabel()).put("day", day).put("dayIndex", getDayIndex()).put("start", start)
            .put("end", end).put("location", location).put("mode", mode).toString();
    }
}
