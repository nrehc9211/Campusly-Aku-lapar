package exception;

/**
 * Thrown by AIHelper when the AI cannot be used: no API key in config.txt, no internet, or the AI server returns an error. Callers catch it and show a fallback.
 */
public class AIServiceException extends CampuslyException {
    public AIServiceException(String message) {
        super(message);
    }
}
