package console;

import app.ServiceHub;
import exception.CampuslyException;
import java.time.LocalDate;
import manager.CalendarManager;
import model.CalendarEntry;
import model.Student;
import util.TextUtil;

/** Calendar: one week, add and delete activities. */
public class CalendarMenu extends TextMenu {
    private final Student me;

    public CalendarMenu(ServiceHub hub, Console con, Student me) {
        super(hub, con);
        this.me = me;
    }

    @Override
    public String getTitle() { return "CALENDAR"; }

    @Override
    public String[] getOptions() { return new String[] { "Show a week", "Add an activity", "Edit an activity", "Delete an activity" }; }

    @Override
    protected void choose(int n) throws CampuslyException {
        switch (n) {
            case 1: {
                String d = con.ask("A date in that week (YYYY-MM-DD, Enter = today)");
                LocalDate day = d.isEmpty() ? LocalDate.now() : TextUtil.parseDate(d);
                CalendarEntry[] list = hub.calendar.getWeek(me.getId(), true, CalendarManager.mondayOf(day));
                String[] lines = new String[list.length];
                for (int i = 0; i < list.length; i++) {
                    lines[i] = list[i].getDate() + " " + (list[i].isAllDay() ? "all day    " : list[i].getStart() + "-" + list[i].getEnd()) + " ["
                        + list[i].getType() + "] " + list[i].getTitleFor(me.getId()) + (list[i].isSaved() ? "  (" + list[i].getId() + ")" : "");
                }
                con.printAll(lines, "Nothing in this week.");
                break;
            }
            case 2:
                hub.calendar.addActivity(me, con.ask("Title"), con.ask("Date (YYYY-MM-DD)"), con.ask("Start (HH:mm)"), con.ask("End (HH:mm)"),
                    con.ask("PUBLIC or BUSY"), con.ask("NONE or WEEKLY"), "");
                saved();
                break;
            case 3:
                hub.calendar.editActivity(me, con.ask("Activity ID").toUpperCase(), con.ask("Title"), con.ask("Date (YYYY-MM-DD)"), con.ask("Start (HH:mm)"),
                    con.ask("End (HH:mm)"), con.ask("PUBLIC or BUSY"), con.ask("NONE or WEEKLY"), "");
                saved();
                break;
            default:
                hub.calendar.deleteActivity(me, con.ask("Activity ID").toUpperCase());
                con.print("  Deleted.");
                break;
        }
    }

    /** Confirms, and warns if the activity overlaps another one. */
    private void saved() {
        String overlap = hub.calendar.getLastOverlap();
        con.print("  Saved." + (overlap.isEmpty() ? "" : " Note: it overlaps " + overlap));
    }
}
