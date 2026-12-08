package exception;

/**
 * Thrown when a txt file cannot be saved (disk full, read-only file, no permission).
 * Callers catch it and show a clear error, instead of silently losing data.
 */
public class SaveFailedException extends CampuslyException {
    public SaveFailedException(String message) {
        super(message);
    }
}
