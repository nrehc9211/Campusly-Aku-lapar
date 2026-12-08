package exception;

/** Thrown when a student already has the maximum number of open question tickets. */
public class TicketLimitException extends CampuslyException {
    public TicketLimitException(String message) {
        super(message);
    }
}
