package model;

import util.JsonBuilder;
import util.TextUtil;

/**
 * One course a student takes (e.g. WIX1002 Fundamentals of Programming).
 * Its weekly class times are ClassSession objects with the same code.
 * courses.txt: studentId|code|name|attended|total
 * (Lines without the two attendance numbers still load; total is 13, or 0 if attendance was not entered yet.)
 */
public class Course {
    private String studentId;
    private String code;
    private String name;
    private int attended = 0;
    private int total = 0;
    /** Attendance below this percentage gives a warning. */
    public static final int MIN_ATTENDANCE = 80;
    /** Every course has 13 classes in a semester. */
    public static final int TOTAL_CLASSES = 13;

    public Course(String studentId, String code, String name) {
        this.studentId = studentId;
        this.code = code;
        this.name = name;
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(studentId, code, name, String.valueOf(attended), String.valueOf(total));
    }

    public String getSummary() {
        return code + " " + name;
    }

    public String getStudentId() { return studentId; }
    public String getCode() { return code; }
    public String getName() { return name; }

    public void setName(String name) { this.name = name; }

    public void setAttendance(int attended) {
        this.attended = attended;
        this.total = TOTAL_CLASSES;
    }

    /** Attendance percentage (rounded down), or -1 if it was not entered yet. */
    public int getAttendancePercent() {
        return total == 0 ? -1 : attended * 100 / total;
    }

    /** True when attendance was entered and is below 80%. */
    public boolean isAttendanceLow() {
        return total > 0 && attended * 100 < MIN_ATTENDANCE * total;
    }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new JsonBuilder().put("code", code).put("name", name).put("attended", attended).put("total", total)
            .put("percent", getAttendancePercent()).put("lowAttendance", isAttendanceLow()).toString();
    }
}
