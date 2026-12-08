package exception;

/**
 * Thrown when a user tries something they are not allowed to do, e.g. editing someone else's post or a Student using an Admin feature.
 */
public class UnauthorizedException extends CampuslyException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
