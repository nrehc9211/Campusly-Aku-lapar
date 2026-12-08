package exception;

/**
 * Thrown when a new personal calendar activity overlaps an activity the
 * student already has at the same time (weekly repeats are checked too).
 */
public class ScheduleConflictException extends CampuslyException {
    public ScheduleConflictException(String message) {
        super(message);
    }
}
