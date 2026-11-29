package evcharging.exception;

/** Thrown when a reservation request or cancellation is not allowed. */
public class InvalidReservationException extends ChargingException {

    public InvalidReservationException(String message) {
        super(message);
    }
}
