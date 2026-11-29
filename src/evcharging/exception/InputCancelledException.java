package evcharging.exception;

/** Thrown by the console menu when the user types "x" to abandon the current action. */
public class InputCancelledException extends Exception {

    public InputCancelledException() {
        super("Action cancelled");
    }
}
