package evcharging.exception;

/**
 * Base class of all checked exceptions of the charging system.
 * Checked = the compiler forces callers to catch it or declare it with "throws".
 */
public class ChargingException extends Exception {

    public ChargingException(String message) {
        super(message);
    }
}
