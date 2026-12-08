package model;

/**
 * The competition day of a confirmed team. One copy is added to every member's
 * calendar by TeamManager.confirmTeam(). It cannot be edited from the Calendar page
 * ("Only the team host can edit this event").
 */
public class TeamActivity extends CalendarEntry {

    public TeamActivity(String id, String ownerId, String title, String date, String start, String end, String teamId) {
        super(id, ownerId, title, date, start, end, "PUBLIC", teamId, "NONE", "");
    }

    @Override
    public String getType() {
        return "TEAM";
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
        return new TeamActivity(id, ownerId, title, newDate, start, end, teamId);
    }
}
