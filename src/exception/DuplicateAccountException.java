package exception;

/**
 * Thrown when someone registers with a student ID or email that already has an account.
 */
public class DuplicateAccountException extends CampuslyException {
    public DuplicateAccountException(String message) {
        super(message);
    }
}
