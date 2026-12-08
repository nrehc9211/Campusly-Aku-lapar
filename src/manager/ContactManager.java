package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.UnauthorizedException;
import model.Admin;
import model.ContactMessage;
import model.User;
import util.FileManager;
import util.TextUtil;

/** Messages from the Contact form (ContactMessage[] messages + int count), saved in messages.txt. */
public class ContactManager {
    private static final int MAX_MESSAGES = 300;
    private static final int MAX_NEW_PER_EMAIL = 3;
    public static final String[] TOPICS = { "Question", "Idea", "Bug", "Partnership" };

    private final ContactMessage[] messages = new ContactMessage[MAX_MESSAGES];
    private int count = 0;
    private int lastNumber = 0;

    /** Reads the saved lines from the txt file into the array and sets the counter. */
    public void load() {
        count = 0;
        String[] lines = FileManager.readLines(FileManager.MESSAGES_FILE);
        for (int i = 0; i < lines.length && count < MAX_MESSAGES; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 7 || !f[0].matches("M\\d{1,8}")) {
                continue;
            }
            messages[count] = new ContactMessage(f[0], f[1], f[2], f[3], f[4], f[5], f[6]);
            count++;
            lastNumber = Math.max(lastNumber, Integer.parseInt(f[0].substring(1)));
        }
    }

    /** Writes every message back to its txt file. */
    private void save()
            throws exception.SaveFailedException {
        String[] lines = new String[count];
        for (int i = 0; i < count; i++) {
            lines[i] = messages[i].toFileLine();
        }
        FileManager.writeLines(FileManager.MESSAGES_FILE, lines, count);
    }

    /** Checks and saves a message. One email can have at most 3 messages that the Admin has not handled. */
    public ContactMessage send(String name, String email, String topic, String text) throws InvalidInputException, ArrayFullException, exception.SaveFailedException {
        String n = TextUtil.requireText("Name", name, 50);
        String e = TextUtil.requireText("Email", email, 80);
        String m = TextUtil.requireText("Message", text, 500);
        if (!TextUtil.isValidEmail(e)) {
            throw new InvalidInputException("Please enter a valid email, e.g. name@siswa.um.edu.my.");
        }
        if (!TextUtil.listContains(TOPICS, topic)) {
            throw new InvalidInputException("Please choose a topic.");
        }
        int waiting = 0;
        for (int i = 0; i < count; i++) {
            if (messages[i].isNew() && messages[i].getEmail().equalsIgnoreCase(e)) {
                if (messages[i].getMessage().equalsIgnoreCase(m)) {
                    throw new InvalidInputException("You already sent this message.");
                }
                waiting++;
            }
        }
        if (waiting >= MAX_NEW_PER_EMAIL) {
            throw new InvalidInputException("You already have " + MAX_NEW_PER_EMAIL + " messages waiting. Please wait for the Admin.");
        }
        if (count == MAX_MESSAGES) {
            throw new ArrayFullException("The inbox is full. Please try again later.");
        }
        lastNumber++;
        ContactMessage c = new ContactMessage("M" + String.format("%04d", lastNumber), TextUtil.today(), n, e, topic, m, "NEW");
        messages[count] = c;
        count++;
        save();
        return c;
    }

    /** Every message, newest first (Admin only). */
    public ContactMessage[] getAll(User admin) throws UnauthorizedException {
        requireAdmin(admin);
        ContactMessage[] result = new ContactMessage[count];
        for (int i = 0; i < count; i++) {
            result[i] = messages[count - 1 - i];
        }
        return result;
    }

    /** The Admin has handled a message. */
    public void markDone(User admin, String id) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(admin);
        messages[indexOf(id)].markDone();
        save();
    }

    /** The Admin deletes a message: the later ones move left. */
    public void delete(User admin, String id) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(admin);
        for (int i = indexOf(id); i < count - 1; i++) {
            messages[i] = messages[i + 1];
        }
        messages[count - 1] = null;
        count--;
        save();
    }

    /** Messages that nobody has handled yet. */
    public int countNew() {
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (messages[i].isNew()) {
                n++;
            }
        }
        return n;
    }

    /** Position in the array found with a loop, or NotFoundException. */
    private int indexOf(String id) throws NotFoundException {
        for (int i = 0; i < count; i++) {
            if (messages[i].getId().equals(id)) {
                return i;
            }
        }
        throw new NotFoundException("There is no message " + id + ".");
    }

    /** Business rule: only the Admin may do this. */
    private void requireAdmin(User u) throws UnauthorizedException {
        if (!(u instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can read contact messages.");
        }
    }
}
