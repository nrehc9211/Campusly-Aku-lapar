package exception;

/**
 * Thrown when user input breaks a rule: empty field, text too long, wrong format (email, date, number), blocked word, wrong OTP code, or an action that is not allowed in the current state.
 */
public class InvalidInputException extends CampuslyException {
    public InvalidInputException(String message) {
        super(message);
    }
}
