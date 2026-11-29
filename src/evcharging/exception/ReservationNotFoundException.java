package evcharging.exception;

/** Thrown when no reservation has the given id. */
public class ReservationNotFoundException extends ChargingException {

    public ReservationNotFoundException(String reservationId) {
        super("No reservation with id '" + reservationId + "'");
    }
}
