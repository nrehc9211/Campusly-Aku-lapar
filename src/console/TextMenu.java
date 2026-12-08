package console;

import app.ServiceHub;
import exception.CampuslyException;
import model.AIResult;
import model.Post;

/**
 * Parent of every text menu. run() is the same for all of them: show the options, read a number with
 * Scanner, do it, and show any custom exception. Each subclass overrides getTitle, getOptions and choose.
 */
public abstract class TextMenu {
    protected final ServiceHub hub;
    protected final Console con;
    private boolean finished;

    public TextMenu(ServiceHub hub, Console con) {
        this.hub = hub;
        this.con = con;
    }

    public abstract String getTitle();

    public abstract String[] getOptions();

    /** Does option number 'n' (1 = first). */
    protected abstract void choose(int n) throws CampuslyException;

    /** Text of option 0. */
    protected String getExitText() {
        return "Back";
    }

    /** Leaves this menu after the current action. */
    protected void finish() {
        finished = true;
    }

    /** Shows the options again and again until 0 is chosen. */
    public void run() {
        finished = false;
        while (!finished) {
            System.out.println();
            con.print("===== " + getTitle() + " =====");
            String[] options = getOptions();
            for (int i = 0; i < options.length; i++) {
                con.print((i + 1) + ". " + options[i]);
            }
            con.print("0. " + getExitText());
            String line = con.readLine("Choose: ");
            int n = line.matches("\\d{1,2}") ? Integer.parseInt(line) : -1;
            if (n == 0) {
                return;
            }
            if (n < 1 || n > options.length) {
                con.print("[InvalidInputException] Please type a number from 0 to " + options.length + ".");
                continue;
            }
            open(n);
        }
    }

    /** Runs one option while holding the lock. A submenu gives the lock back while it is open. */
    private void open(int n) {
        con.getLock().lock();
        try {
            choose(n);
        } catch (exception.SaveFailedException e) {
            hub.reloadAll();                    // undo the change in memory: the files were not changed
            con.print("[" + e.getClass().getSimpleName() + "] " + e.getMessage() + " Your change was not saved.");
        } catch (CampuslyException e) {
            con.print("[" + e.getClass().getSimpleName() + "] " + e.getMessage());
        } finally {
            con.getLock().unlock();
        }
    }

    /** Opens a submenu; the lock is free while it is open. */
    protected void openMenu(TextMenu menu) {
        con.getLock().unlock();
        try {
            menu.run();
        } finally {
            con.getLock().lock();
        }
    }

    /** Prints a result. */
    protected void show(Post[] posts, String emptyText) {
        String[] lines = new String[posts.length];
        for (int i = 0; i < posts.length; i++) {
            lines[i] = posts[i].getSummary();              // polymorphism: each kind of post describes itself
        }
        con.printAll(lines, emptyText);
    }

    /** Prints a result. */
    protected void show(AIResult r) {
        if (r.getNote() != null && !r.getNote().isEmpty()) {
            con.print("  (" + r.getNote() + ")");
        }
        con.print(r.getText());
    }

    /** Asks for a whole number, or InvalidInputException. */
    protected int askInt(String label) throws exception.InvalidInputException {
        try {
            return Integer.parseInt(con.ask(label));
        } catch (NumberFormatException e) {
            throw new exception.InvalidInputException(label + " must be a whole number.");
        }
    }

    /** Asks for a price, or InvalidInputException. */
    protected double askPrice(String label) throws exception.InvalidInputException {
        try {
            return Double.parseDouble(con.ask(label));
        } catch (NumberFormatException e) {
            throw new exception.InvalidInputException(label + " must be a number, e.g. 25 or 12.50.");
        }
    }
}
