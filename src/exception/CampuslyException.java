package exception;

/**
 * Parent class of every custom exception in Campusly.
 * Because all our exceptions extend this class, the GUI (or the test console)
 * can catch CampuslyException once and still show the exact subclass name.
 */
public class CampuslyException extends Exception {
    public CampuslyException(String message) {
        super(message);
    }
}
