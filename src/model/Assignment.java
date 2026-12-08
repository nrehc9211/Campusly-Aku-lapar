package model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import util.TextUtil;

/**
 * One assignment / deadline from Spectrum (entered or imported by the student).
 * assignments.txt: id|studentId|courseCode|title|dueDate|DONE or NOT_DONE
 */
public class Assignment {
    private String id;
    private String studentId;
    private String courseCode;
    private String title;
    private String dueDate;     // YYYY-MM-DD, so normal String order is also date order
    private boolean done;

    public Assignment(String id, String studentId, String courseCode, String title, String dueDate, boolean done) {
        this.id = id;
        this.studentId = studentId;
        this.courseCode = courseCode;
        this.title = title;
        this.dueDate = dueDate;
        this.done = done;
    }

    /** Days from today to the due date (negative = overdue). */
    public long daysLeft() {
        return ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(dueDate));
    }

    /** One line of the txt file (the opposite of load). */
    public String toFileLine() {
        return TextUtil.join(id, studentId, courseCode, title, dueDate, done ? "DONE" : "NOT_DONE");
    }

    public String getSummary() {
        String when;
        long d = daysLeft();
        if (done) {
            when = "done";
        } else if (d < 0) {
            when = "OVERDUE by " + (-d) + " day(s)";
        } else if (d == 0) {
            when = "due TODAY";
        } else {
            when = d + " day(s) left";
        }
        return id + " | " + courseCode + " | " + title + " | due " + dueDate + " | " + when;
    }

    public String getId() { return id; }
    public String getStudentId() { return studentId; }
    public String getCourseCode() { return courseCode; }
    public String getTitle() { return title; }
    public String getDueDate() { return dueDate; }
    public boolean isDone() { return done; }

    public void markDone() { done = true; }

    /** The data the web page needs, as JSON text. */
    public String toJson() {
        return new util.JsonBuilder().put("id", id).put("courseCode", courseCode).put("title", title)
            .put("dueDate", dueDate).put("done", done).put("daysLeft", (int) daysLeft()).toString();
    }
}
