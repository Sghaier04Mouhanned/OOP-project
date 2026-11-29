package evcharging.model;

/**
 * One plug of a charging station.
 *
 * Course concepts: encapsulation, default (package-private) access for the
 * constructor so that only ChargingStation can create ports (composition),
 * enum used as a state field.
 */
public class ChargingPort {

    private final String portId;
    private final double maxPowerKw;
    private PortStatus status;
    private boolean occupied;   // a vehicle is plugged in (kept even while the port is out of service)
    private int occupiedMinutes;

    // No modifier = package-private: a port can only be created by its station.
    ChargingPort(String portId, double maxPowerKw) {
        if (portId == null || portId.trim().isEmpty()) {
            throw new IllegalArgumentException("Port id cannot be empty");
        }
        if (maxPowerKw <= 0) {
            throw new IllegalArgumentException("Port power must be positive");
        }
        this.portId = portId.trim().toUpperCase();
        this.maxPowerKw = maxPowerKw;
        this.status = PortStatus.AVAILABLE;
        this.occupiedMinutes = 0;
    }

    public String getPortId() {
        return portId;
    }

    public double getMaxPowerKw() {
        return maxPowerKw;
    }

    public PortStatus getStatus() {
        return status;
    }

    public int getOccupiedMinutes() {
        return occupiedMinutes;
    }

    public boolean isAvailable() {
        return status == PortStatus.AVAILABLE;
    }

    /** true while a vehicle is plugged in, even if the port broke in the meantime. */
    public boolean isOccupied() {
        return occupied;
    }

    /** Marks the port as used by a vehicle. */
    public void occupy() {
        if (!isAvailable()) {
            throw new IllegalStateException("Port " + portId + " is " + status);
        }
        occupied = true;
        status = PortStatus.OCCUPIED;
    }

    /** Frees the port. A port that is out of service stays out of service. */
    public void release() {
        occupied = false;
        if (status == PortStatus.OCCUPIED) {
            status = PortStatus.AVAILABLE;
        }
    }

    /**
     * true = put the port out of service, false = repair it.
     * A repaired port that still has a vehicle plugged in goes back to OCCUPIED,
     * never to AVAILABLE, so it can never be given to a second vehicle.
     */
    public void setOutOfService(boolean value) {
        if (value) {
            status = PortStatus.OUT_OF_SERVICE;
        } else if (status == PortStatus.OUT_OF_SERVICE) {
            status = occupied ? PortStatus.OCCUPIED : PortStatus.AVAILABLE;
        }
    }

    /** Adds charging minutes, used for the utilization report. */
    public void recordUsage(int minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Minutes cannot be negative");
        }
        occupiedMinutes += minutes;
    }

    @Override
    public String toString() {
        return portId + " [" + String.format("%.0f", maxPowerKw) + " kW, " + status + "]";
    }
}
