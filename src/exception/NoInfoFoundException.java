package exception;

/**
 * Thrown when the campus assistant finds no matching FAQ entry (so the AI is not called), or when there is nothing to plan.
 */
public class NoInfoFoundException extends CampuslyException {
    public NoInfoFoundException(String message) {
        super(message);
    }
}
