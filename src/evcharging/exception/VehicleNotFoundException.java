package evcharging.exception;

/** Thrown when no registered vehicle has the given id. */
public class VehicleNotFoundException extends ChargingException {

    public VehicleNotFoundException(String vehicleId) {
        super("No vehicle registered with id '" + vehicleId + "'");
    }
}
