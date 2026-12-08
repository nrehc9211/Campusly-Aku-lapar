package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.Admin;
import model.Event;
import model.User;
import util.FileManager;
import util.TextUtil;

/**
 * Competitions (Event[] + counter, events.txt).
 * Students add a competition from the "Host a team" form when it is not in the dropdown;
 * if the same name + date already exists, the existing one is reused (no duplicates).
 * The Admin can verify, edit and delete competitions.
 */
public class EventManager {
    private static final int MAX_EVENTS = 200;

    private Event[] events = new Event[MAX_EVENTS];
    private int eventCount = 0;
    private int nextNumber = 1;

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        eventCount = 0;
        nextNumber = 1;
        String[] lines = FileManager.readLines(FileManager.EVENTS_FILE);
        for (int i = 0; i < lines.length; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 8 || eventCount == MAX_EVENTS) {
                continue;
            }
            try {
                TextUtil.parseDate(f[2]);
            } catch (InvalidInputException e) {
                continue;                                  // skip a line with a broken date
            }
            events[eventCount] = new Event(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7]);
            eventCount++;
            try {
                int n = Integer.parseInt(f[0].substring(1));
                if (n >= nextNumber) {
                    nextNumber = n + 1;
                }
            } catch (NumberFormatException | StringIndexOutOfBoundsException e) {
                // unusual ID: ignore
            }
        }
    }

    /** Writes every stored object back to its txt file. */
    public void save()
            throws exception.SaveFailedException {
        String[] lines = new String[eventCount];
        for (int i = 0; i < eventCount; i++) {
            lines[i] = events[i].toFileLine();
        }
        FileManager.writeLines(FileManager.EVENTS_FILE, lines, eventCount);
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String id) {
        for (int i = 0; i < eventCount; i++) {
            if (events[i].getId().equalsIgnoreCase(id.trim())) {
                return i;
            }
        }
        return -1;
    }

    /** The competition with this ID, or NotFoundException. */
    public Event findById(String id) throws NotFoundException {
        int idx = TextUtil.isBlank(id) ? -1 : indexOf(id);
        if (idx == -1) {
            throw new NotFoundException("No competition with ID " + id + ".");
        }
        return events[idx];
    }

    /** Returns the existing competition with the same name and date, or null. */
    public Event findDuplicate(String name, String date) {
        for (int i = 0; i < eventCount; i++) {
            if (events[i].sameAs(name, date)) {
                return events[i];
            }
        }
        return null;
    }

    /**
     * Adds a student's competition (UNVERIFIED), or returns the existing one if it is a duplicate.
     * The date must be today or later.
     */
    public Event addEvent(User creator, String name, String date, String organiser, String details, String link)
            throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        String n = TextUtil.requireText("Competition name", name, 80);
        java.time.LocalDate day = TextUtil.parseDate(date);
        if (day.isBefore(java.time.LocalDate.now())) {
            throw new InvalidInputException("The competition date has already passed.");
        }
        Event dup = findDuplicate(n, day.toString());
        if (dup != null) {
            return dup;
        }
        String org = TextUtil.requireText("Organiser", organiser, 60);
        String det = TextUtil.optionalText("Details", details, 300);
        String lk = TextUtil.optionalText("Link", link, 200);
        if (eventCount == MAX_EVENTS) {
            throw new ArrayFullException("No more competitions can be added (max " + MAX_EVENTS + ").");
        }
        String status = (creator instanceof Admin) ? "VERIFIED" : "UNVERIFIED";
        Event e = new Event(String.format("E%04d", nextNumber), n, day.toString(), org, det, lk, status, creator.getId());
        nextNumber++;
        events[eventCount] = e;
        eventCount++;
        save();
        return e;
    }

    /** Competitions for the dropdown: not past, earliest first. */
    public Event[] getUpcoming() {
        return filter(false);
    }

    /** Every competition, earliest first (Admin page and report). */
    public Event[] getAll() {
        return filter(true);
    }

    /** All competitions, or only the upcoming ones, sorted by date. */
    private Event[] filter(boolean includePast) {
        int n = 0;
        for (int i = 0; i < eventCount; i++) {
            if (includePast || !events[i].isPast()) {
                n++;
            }
        }
        Event[] result = new Event[n];
        int k = 0;
        for (int i = 0; i < eventCount; i++) {
            if (includePast || !events[i].isPast()) {
                result[k] = events[i];
                k++;
            }
        }
        for (int i = 0; i < result.length - 1; i++) {          // selection sort by date
            int min = i;
            for (int j = i + 1; j < result.length; j++) {
                if (result[j].getDate().compareTo(result[min].getDate()) < 0) {
                    min = j;
                }
            }
            Event tmp = result[i];
            result[i] = result[min];
            result[min] = tmp;
        }
        return result;
    }

    // ---------- Admin ----------

    /** Business rule: only the Admin may do this. */
    private void requireAdmin(User u) throws UnauthorizedException {
        if (!(u instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can manage competitions.");
        }
    }

    /** The Admin confirms that a competition is real. */
    public void verify(User admin, String id) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(admin);
        findById(id).verify();
        save();
    }

    /** The Admin corrects a competition. */
    public void edit(User admin, String id, String name, String date, String organiser, String details, String link)
            throws UnauthorizedException, NotFoundException, InvalidInputException, exception.SaveFailedException {
        requireAdmin(admin);
        Event e = findById(id);
        e.update(TextUtil.requireText("Competition name", name, 80), TextUtil.parseDate(date).toString(),
            TextUtil.requireText("Organiser", organiser, 60), TextUtil.optionalText("Details", details, 300),
            TextUtil.optionalText("Link", link, 200));
        save();
    }

    /** The Admin deletes a competition. */
    public void delete(User admin, String id) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(admin);
        int idx = indexOf(findById(id).getId());
        for (int i = idx; i < eventCount - 1; i++) {
            events[i] = events[i + 1];
        }
        events[eventCount - 1] = null;
        eventCount--;
        save();
    }

    /** Competitions waiting for the Admin. */
    public int countUnverified() {
        int n = 0;
        for (int i = 0; i < eventCount; i++) {
            if (!events[i].isVerified()) {
                n++;
            }
        }
        return n;
    }

    public int getCount() {
        return eventCount;
    }
}
