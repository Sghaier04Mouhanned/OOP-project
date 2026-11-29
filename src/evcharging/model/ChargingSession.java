package evcharging.model;

/**
 * One charging session: a vehicle connected to a port for some time.
 *
 * Course concepts: package-private constructor (only Reservation can start a
 * session, so the session belongs to its reservation = composition),
 * associations to other objects, enum state.
 */
public class ChargingSession {

    private final ElectricVehicle vehicle;
    private final ChargingPort port;
    private final int startTime;
    private int endTime;
    private double energyDeliveredKwh;
    private SessionStatus status;

    // Package-private: created only by Reservation.startSession(...)
    ChargingSession(ElectricVehicle vehicle, ChargingPort port, int startTime) {
        this.vehicle = vehicle;
        this.port = port;
        this.startTime = startTime;
        this.endTime = -1;            // -1 means "not finished yet"
        this.energyDeliveredKwh = 0.0;
        this.status = SessionStatus.IN_PROGRESS;
    }

    public ElectricVehicle getVehicle() {
        return vehicle;
    }

    public ChargingPort getPort() {
        return port;
    }

    public int getStartTime() {
        return startTime;
    }

    public int getEndTime() {
        return endTime;
    }

    public double getEnergyDeliveredKwh() {
        return energyDeliveredKwh;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public boolean isInProgress() {
        return status == SessionStatus.IN_PROGRESS;
    }

    /** Charges the vehicle and records how long the port was used. */
    public void addProgress(double energyKwh, int minutes) {
        if (!isInProgress()) {
            throw new IllegalStateException("Session is already " + status);
        }
        vehicle.charge(energyKwh);
        energyDeliveredKwh += energyKwh;
        port.recordUsage(minutes);
    }

    public void complete(int time) {
        finish(time, SessionStatus.COMPLETED);
    }

    public void interrupt(int time) {
        finish(time, SessionStatus.INTERRUPTED);
    }

    // Shared code for complete() and interrupt()
    private void finish(int time, SessionStatus newStatus) {
        if (!isInProgress()) {
            throw new IllegalStateException("Session is already " + status);
        }
        endTime = time;
        status = newStatus;
        port.release();
    }

    /** Length of the session in minutes (until now if it is still running). */
    public int getDurationMinutes(int currentTime) {
        int end = (endTime >= 0) ? endTime : currentTime;
        return end - startTime;
    }

    @Override
    public String toString() {
        String end = (endTime >= 0) ? String.valueOf(endTime) : "...";
        return vehicle.getVehicleId() + " on " + port.getPortId() + " | t=" + startTime
                + " -> " + end + " min | " + String.format("%.2f", energyDeliveredKwh)
                + " kWh | " + status;
    }
}
