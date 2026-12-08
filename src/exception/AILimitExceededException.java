package exception;

/**
 * Thrown when a user has used up their AI requests for today (limit is AI_DAILY_LIMIT in config.txt).
 */
public class AILimitExceededException extends CampuslyException {
    public AILimitExceededException(String message) {
        super(message);
    }
}
