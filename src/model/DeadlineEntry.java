package model;

/**
 * An assignment deadline shown at the top of a calendar day.
 * It is made from an Assignment each time the calendar is shown, so it is never saved,
 * never edited here, and never shown to other people.
 */
public class DeadlineEntry extends CalendarEntry {

    public DeadlineEntry(Assignment a) {
        super(a.getId(), a.getStudentId(), a.getCourseCode() + " " + a.getTitle() + " due",
            a.getDueDate(), "00:00", "00:00", "BUSY", "", "NONE", "");
    }

    private DeadlineEntry(String id, String ownerId, String title, String date) {
        super(id, ownerId, title, date, "00:00", "00:00", "BUSY", "", "NONE", "");
    }

    @Override
    public String getType() {
        return "DEADLINE";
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
        return new DeadlineEntry(id, ownerId, title, newDate);
    }

    /** Deadlines are private: other people never get the title. */
    @Override
    public String getTitleFor(String viewerId) {
        return ownerId.equals(viewerId) ? title : "Busy";
    }
}
