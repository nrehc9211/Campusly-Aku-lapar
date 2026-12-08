package model;

/**
 * A weekly class from the Spectrum timetable, shown in the Calendar.
 * Like DeadlineEntry it is made from another file (classes.txt) every time a week is shown,
 * so it is never saved in calendar.txt and cannot be edited from the Calendar page
 * (the student changes it on the Spectrum page instead).
 * Other people only see "Busy" (getTitleFor is inherited: visibility is BUSY).
 */
public class ClassEntry extends CalendarEntry {

    public ClassEntry(ClassSession c, String courseName, String date) {
        super(c.getId(), c.getStudentId(), titleOf(c, courseName), date, c.getStart(), c.getEnd(),
            "BUSY", "", "NONE", "");
    }

    private ClassEntry(String id, String ownerId, String title, String date, String start, String end) {
        super(id, ownerId, title, date, start, end, "BUSY", "", "NONE", "");
    }

    /** "WIX1002 Lecture - DK1" or "WIX1002 Tutorial - Online". */
    private static String titleOf(ClassSession c, String courseName) {
        String where = c.getMode().equals("ONLINE") ? "Online" : c.getLocation();
        return c.getCourseCode() + " " + c.getTypeLabel() + (where.isEmpty() ? "" : " \u00b7 " + where);
    }

    @Override
    public String getType() {
        return "CLASS";
    }

    @Override
    public boolean canEdit(User user) {
        return false;
    }

    @Override
    public boolean isSaved() {
        return false;
    }

    @Override
    public CalendarEntry copyForDate(String newDate) {
        return new ClassEntry(id, ownerId, title, newDate, start, end);
    }
}
