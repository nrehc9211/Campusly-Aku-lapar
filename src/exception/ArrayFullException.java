package exception;

/**
 * Thrown when a plain array has no free space left (we do not use ArrayList, so arrays have a fixed size).
 */
public class ArrayFullException extends CampuslyException {
    public ArrayFullException(String message) {
        super(message);
    }
}
