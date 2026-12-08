package manager;

import exception.ArrayFullException;
import exception.InvalidInputException;
import exception.NotFoundException;
import exception.TicketLimitException;
import exception.UnauthorizedException;
import model.Admin;
import model.Ticket;
import model.User;
import util.FileManager;
import util.TextUtil;

/** Question tickets (Ticket[] tickets + int count), saved in tickets.txt. */
public class TicketManager {
    private static final int MAX_TICKETS = 500;
    public static final int MAX_OPEN = 5;

    private final Ticket[] tickets = new Ticket[MAX_TICKETS];
    private int count = 0;
    private int lastNumber = 0;

    /** Reads the saved lines from the txt file into the array(s) and sets the counter(s). */
    public void load() {
        count = 0;
        String[] lines = FileManager.readLines(FileManager.TICKETS_FILE);
        for (int i = 0; i < lines.length && count < MAX_TICKETS; i++) {
            String[] f = TextUtil.fields(lines[i]);
            if (f.length < 7 || !f[0].matches("Q\\d{1,8}")) {
                continue;
            }
            tickets[count] = new Ticket(f[0], f[1], f[2], f[3], f[4], f[5], f[6]);
            count++;
            lastNumber = Math.max(lastNumber, Integer.parseInt(f[0].substring(1)));
        }
    }

    /** Writes every stored object back to its txt file. */
    private void save()
            throws exception.SaveFailedException {
        String[] lines = new String[count];
        for (int i = 0; i < count; i++) {
            lines[i] = tickets[i].toFileLine();
        }
        FileManager.writeLines(FileManager.TICKETS_FILE, lines, count);
    }

    /** Max 5 open tickets per student, and the same question only once. */
    public Ticket create(User user, String question) throws InvalidInputException, TicketLimitException, ArrayFullException, exception.SaveFailedException {
        String q = TextUtil.requireText("Question", question, 300);
        int open = 0;
        for (int i = 0; i < count; i++) {
            if (tickets[i].getUserId().equals(user.getId()) && tickets[i].isOpen()) {
                if (tickets[i].getQuestion().equalsIgnoreCase(q)) {
                    throw new InvalidInputException("You already sent this question (" + tickets[i].getId() + "). Please wait for the answer.");
                }
                open++;
            }
        }
        if (open >= MAX_OPEN) {
            throw new TicketLimitException("You already have " + MAX_OPEN + " open tickets. Please wait for an answer first.");
        }
        if (count == MAX_TICKETS) {
            throw new ArrayFullException("The ticket list is full. Please try again later.");
        }
        lastNumber++;
        Ticket t = new Ticket("Q" + String.format("%04d", lastNumber), user.getId(), q, "OPEN", TextUtil.today(), "", "");
        tickets[count] = t;
        count++;
        save();
        return t;
    }

    /** This user's tickets, newest first. */
    public Ticket[] getFor(String userId) {
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (tickets[i].getUserId().equals(userId)) {
                n++;
            }
        }
        Ticket[] result = new Ticket[n];
        int k = 0;
        for (int i = count - 1; i >= 0; i--) {
            if (tickets[i].getUserId().equals(userId)) {
                result[k] = tickets[i];
                k++;
            }
        }
        return result;
    }

    /** Every ticket, newest first (Admin only). */
    public Ticket[] getAll(User admin) throws UnauthorizedException {
        requireAdmin(admin);
        Ticket[] result = new Ticket[count];
        for (int i = 0; i < count; i++) {
            result[i] = tickets[count - 1 - i];
        }
        return result;
    }

    /** The Admin answers a ticket; the student sees the reply. */
    public Ticket answer(User admin, String id, String text) throws UnauthorizedException, NotFoundException, InvalidInputException, exception.SaveFailedException {
        requireAdmin(admin);
        Ticket t = tickets[indexOf(id)];
        t.setAnswer(TextUtil.requireText("Answer", text, 1000));
        save();
        return t;
    }

    /** The Admin deletes a ticket. */
    public void delete(User admin, String id) throws UnauthorizedException, NotFoundException, exception.SaveFailedException {
        requireAdmin(admin);
        removeAt(indexOf(id));
        save();
    }

    /** Called when an account is deleted, because the user ID may be used again later. */
    public void removeFor(String userId)
            throws exception.SaveFailedException {
        for (int i = count - 1; i >= 0; i--) {
            if (tickets[i].getUserId().equals(userId)) {
                removeAt(i);
            }
        }
        save();
    }

    /** Tickets that are waiting for an answer. */
    public int countOpen() {
        int n = 0;
        for (int i = 0; i < count; i++) {
            if (tickets[i].isOpen()) {
                n++;
            }
        }
        return n;
    }

    /** Deletes one element: the later ones move left and the counter goes down. */
    private void removeAt(int idx) {
        for (int i = idx; i < count - 1; i++) {
            tickets[i] = tickets[i + 1];
        }
        tickets[count - 1] = null;
        count--;
    }

    /** Position in the array found with a loop, or -1. */
    private int indexOf(String id) throws NotFoundException {
        for (int i = 0; i < count; i++) {
            if (tickets[i].getId().equals(id)) {
                return i;
            }
        }
        throw new NotFoundException("There is no ticket " + id + ".");
    }

    /** Business rule: only the Admin may do this. */
    private void requireAdmin(User u) throws UnauthorizedException {
        if (!(u instanceof Admin)) {
            throw new UnauthorizedException("Only the Admin can manage question tickets.");
        }
    }
}
