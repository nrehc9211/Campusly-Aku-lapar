package exception;

/**
 * Thrown when an ID (post, request, course, assignment, user, FAQ entry) or a file does not exist.
 */
public class NotFoundException extends CampuslyException {
    public NotFoundException(String message) {
        super(message);
    }
}
