package exception;

/**
 * Thrown when login fails: unknown ID/email, wrong password, or the account is locked after 3 wrong passwords.
 */
public class LoginFailedException extends CampuslyException {
    public LoginFailedException(String message) {
        super(message);
    }
}
