package model;

/** An activity the student adds (class, part-time job, club). Only the owner can edit it. */
public class PersonalActivity extends CalendarEntry {

    public PersonalActivity(String id, String ownerId, String title, String date, String start, String end,
                            String visibility, String repeat, String repeatUntil) {
        super(id, ownerId, title, date, start, end, visibility, "", repeat, repeatUntil);
    }

    @Override
    public String getType() {
        return "PERSONAL";
    }

    @Override
    public boolean canEdit(User user) {
        return ownerId.equals(user.getId());
    }

    @Override
    public boolean isSaved() {
        return true;
    }

    @Override
    public CalendarEntry copyForDate(String newDate) {
        return new PersonalActivity(id, ownerId, title, newDate, start, end, visibility, repeat, repeatUntil);
    }
}
