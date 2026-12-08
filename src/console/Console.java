package console;

import java.util.Scanner;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Keyboard input (Scanner) and screen output of the text menu.
 * The text menu and the website use the same managers. Only one of them may change data at a time,
 * so a menu action holds the lock and gives it back while it waits for the user to type.
 */
public class Console {
    private final Scanner in = new Scanner(System.in);
    private final ReentrantLock lock;

    public Console(ReentrantLock lock) {
        this.lock = lock;
    }

    public ReentrantLock getLock() {
        return lock;
    }

    /** Reads one line. IllegalStateException = there is no keyboard (e.g. started in the background). */
    public String readLine(String label) {
        System.out.print(plain(label));
        System.out.flush();
        if (!in.hasNextLine()) {
            throw new IllegalStateException("no keyboard input");
        }
        return in.nextLine().trim();
    }

    /** Asks for one value inside a menu action. */
    public String ask(String label) {
        lock.unlock();
        try {
            return readLine("  " + label + ": ");
        } finally {
            lock.lock();
        }
    }

    /** Asks a yes / no question. */
    public boolean confirm(String question) {
        return ask(question + " (y/n)").equalsIgnoreCase("y");
    }

    /** Prints text; signs that the Windows command window cannot show are replaced. */
    public void print(String text) {
        System.out.println(plain(text));
    }

    /** Replaces signs that the command window cannot show. */
    private static String plain(String text) {
        return text.replace('\u00b7', '-').replace('\u2013', '-').replace('\u2014', '-').replace('\u2019', '\'')
            .replace('\u201c', '"').replace('\u201d', '"').replace('\u00e9', 'e').replace('\u2022', '*').replace("**", "");
    }

    /** Prints the lines, or the given text if there are none. */
    public void printAll(String[] lines, String emptyText) {
        if (lines.length == 0) {
            print("  " + emptyText);
        }
        for (int i = 0; i < lines.length; i++) {
            print("  " + lines[i]);
        }
    }
}
