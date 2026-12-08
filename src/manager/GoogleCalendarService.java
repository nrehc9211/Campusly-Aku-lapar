package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import java.time.LocalDate;
import model.User;
import util.IcsReader;

/**
 * Copies a student's Google Calendar into Campusly. The student exports the calendar as an .ics file
 * and imports it here; nothing is downloaded and no Google account is connected.
 * Events from 30 days ago to 180 days ahead are kept (GoogleActivity in calendar.txt).
 */
public class GoogleCalendarService {
    private final CalendarManager calendar;

    public GoogleCalendarService(CalendarManager calendar) {
        this.calendar = calendar;
    }

    /** Reads the text of an .ics file. Importing again replaces the events of the last import. */
    public int importText(User u, String text) throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        if (text == null || !text.contains("BEGIN:VCALENDAR")) {
            throw new InvalidInputException("This is not a calendar (.ics) file.");
        }
        LocalDate today = LocalDate.now();
        return calendar.replaceGoogle(u.getId(), new IcsReader(text, today.minusDays(30), today.plusDays(180)));
    }

    /** Removes every imported Google event of this person. */
    public void removeAll(String userId)
            throws exception.SaveFailedException {
        calendar.removeGoogle(userId);
    }
}
