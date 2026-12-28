package health.ashwadhama.common.exception;

/** Use a fixed, client-safe description that reveals no resource identifiers. */
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
