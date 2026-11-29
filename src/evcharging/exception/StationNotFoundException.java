package evcharging.exception;

/** Thrown when no station has the given id. */
public class StationNotFoundException extends ChargingException {

    public StationNotFoundException(String stationId) {
        super("No station with id '" + stationId + "'");
    }
}
