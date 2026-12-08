package console;

import app.ServiceHub;
import exception.CampuslyException;
import model.Assignment;
import model.ClassSession;
import model.Course;
import model.Student;
import util.FileManager;

/** Spectrum courses, attendance, weekly classes, deadlines and the AI study planner. */
public class CourseMenu extends TextMenu {
    private final Student me;

    public CourseMenu(ServiceHub hub, Console con, Student me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "SPECTRUM COURSES"; }

    @Override
    public String[] getOptions() {
        return new String[] { "Show everything", "Add a course", "Enter attendance", "Add a class", "Add a deadline", "Mark a deadline as done",
            "Delete a course", "Delete a class", "Delete a deadline", "Import data/spectrum_import.txt", "Study plan for this week (AI)" };
    }

    @Override
    protected void choose(int n) throws CampuslyException {
        switch (n) {
            case 1: showAll(); return;
            case 2: hub.courses.addCourse(me, con.ask("Course code"), con.ask("Course name")); break;
            case 3: hub.courses.setAttendance(me, con.ask("Course code").toUpperCase(), con.ask("Classes attended (out of " + Course.TOTAL_CLASSES + ")")); break;
            case 4:
                hub.courses.addClass(me, con.ask("Course code"), con.ask("Course name"), con.ask("Lecture, Tutorial, Lab or Other"), con.ask("Day (MON..SUN)"),
                    con.ask("Start (HH:mm)"), con.ask("End (HH:mm)"), con.ask("Location"), con.ask("ONLINE or OFFLINE"));
                break;
            case 5: hub.courses.addAssignment(me, con.ask("Course code"), con.ask("Title"), con.ask("Due date (YYYY-MM-DD)")); break;
            case 6: hub.courses.markAssignmentDone(me, con.ask("Deadline ID").toUpperCase()); break;
            case 7: hub.courses.deleteCourse(me, con.ask("Course code").toUpperCase()); break;
            case 8: hub.courses.deleteClass(me, con.ask("Class ID").toUpperCase()); break;
            case 9: hub.courses.deleteAssignment(me, con.ask("Deadline ID").toUpperCase()); break;
            case 10: con.print(hub.courses.importFromFile(me, FileManager.SPECTRUM_IMPORT_FILE)); return;
            default: show(hub.planner.plan(me)); return;
        }
        con.print("  Saved.");
    }

    /** Prints courses with attendance, weekly classes and deadlines. */
    private void showAll() {
        Course[] c = hub.courses.getCoursesFor(me.getId());
        for (int i = 0; i < c.length; i++) {
            int p = c[i].getAttendancePercent();
            con.print("  " + c[i].getSummary() + " | attendance " + (p < 0 ? "not entered" : p + "%") + (c[i].isAttendanceLow() ? "  << BELOW 80%" : ""));
        }
        if (c.length == 0) {
            con.print("  No courses yet.");
        }
        ClassSession[] k = hub.courses.getClassesFor(me.getId());
        for (int i = 0; i < k.length; i++) {
            con.print("  " + k[i].getId() + "  " + k[i].getSummary());
        }
        Assignment[] a = hub.courses.getAssignmentsFor(me.getId(), true);
        for (int i = 0; i < a.length; i++) {
            con.print("  " + a[i].getSummary());
        }
    }
}
