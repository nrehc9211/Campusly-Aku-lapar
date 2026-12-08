package model;

/**
 * An event imported from the student's Google Calendar .ics file (type GOOGLE in calendar.txt).
 * Every import replaces all of them, so they can only be changed in Google Calendar.
 * Other people only ever see "Busy".
 */
public class GoogleActivity extends CalendarEntry {

    public GoogleActivity(String id, String ownerId, String title, String date, String start, String end) {
        super(id, ownerId, title, date, start, end, "BUSY", "", "NONE", "");
    }

    @Override
    public String getType() {
        return "GOOGLE";
    }

    @Override
    public boolean canEdit(User user) {
        return false;
    }

    @Override
    public boolean isSaved() {
        return true;
    }

    @Override
    public CalendarEntry copyForDate(String newDate) {
        return new GoogleActivity(id, ownerId, title, newDate, start, end);
    }
}
