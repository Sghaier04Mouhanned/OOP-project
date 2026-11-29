package evcharging.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A request from a vehicle to charge at a station.
 *
 * Course concepts: static counter shared by all objects, Comparable
 * interface (natural order = arrival order), composition with
 * ChargingSession, ArrayList, switch on an enum, overriding toString.
 */
public class Reservation implements Comparable<Reservation> {

    private static int nextNumber = 1;   // static: one counter for the whole class

    private final String reservationId;
    private final int sequenceNumber;    // breaks ties when two requests arrive at the same time
    private final ElectricVehicle vehicle;
    private final ChargingStation station;
    private final int requestTime;
    private final double targetChargeLevel;
    private final Priority priority;
    private ReservationStatus status;
    // Usually one session. A new one is added when charging resumes after a port failure.
    private final List<ChargingSession> sessions = new ArrayList<ChargingSession>();
    private int cancelTime = -1;

    public Reservation(ElectricVehicle vehicle, ChargingStation station, int requestTime,
                       double targetChargeLevel, Priority priority) {
        if (vehicle == null || station == null || priority == null) {
            throw new IllegalArgumentException("Vehicle, station and priority are required");
        }
        if (targetChargeLevel <= 0 || targetChargeLevel > 100) {
            throw new IllegalArgumentException("Target charge level must be in (0, 100]");
        }
        this.sequenceNumber = nextNumber++;
        this.reservationId = "R" + sequenceNumber;
        this.vehicle = vehicle;
        this.station = station;
        this.requestTime = requestTime;
        this.targetChargeLevel = targetChargeLevel;
        this.priority = priority;
        this.status = ReservationStatus.WAITING;
    }

    public String getReservationId() {
        return reservationId;
    }

    public ElectricVehicle getVehicle() {
        return vehicle;
    }

    public ChargingStation getStation() {
        return station;
    }

    public int getRequestTime() {
        return requestTime;
    }

    public double getTargetChargeLevel() {
        return targetChargeLevel;
    }

    public Priority getPriority() {
        return priority;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    /** The current (or last) charging session, or null if the vehicle never got a port. */
    public ChargingSession getSession() {
        if (sessions.isEmpty()) {
            return null;
        }
        return sessions.get(sessions.size() - 1);
    }

    /** All sessions of this reservation, in order (a copy). */
    public List<ChargingSession> getSessions() {
        return new ArrayList<ChargingSession>(sessions);
    }

    /** Energy delivered over all sessions of this reservation. */
    public double getTotalEnergyDeliveredKwh() {
        double total = 0;
        for (ChargingSession s : sessions) {
            total += s.getEnergyDeliveredKwh();
        }
        return total;
    }

    public boolean isWaiting() {
        return status == ReservationStatus.WAITING;
    }

    public boolean isActive() {
        return status == ReservationStatus.ACTIVE;
    }

    /** Only waiting or active reservations can be cancelled. */
    public boolean isCancellable() {
        return status == ReservationStatus.WAITING || status == ReservationStatus.ACTIVE;
    }

    /** Assigns a port: the port becomes occupied and a new session starts. */
    public ChargingSession startSession(ChargingPort port, int time) {
        if (!isWaiting()) {
            throw new IllegalStateException(reservationId + " is " + status + ", not WAITING");
        }
        port.occupy();
        ChargingSession session = new ChargingSession(vehicle, port, time);
        sessions.add(session);
        status = ReservationStatus.ACTIVE;
        return session;
    }

    public void complete(int time) {
        if (!isActive()) {
            throw new IllegalStateException(reservationId + " is not ACTIVE");
        }
        getSession().complete(time);
        status = ReservationStatus.COMPLETED;
    }

    /**
     * The port failed during charging: the session is interrupted and the
     * reservation goes back to the queue. It keeps its original request time,
     * so it does not lose its place.
     */
    public void requeue(int time) {
        if (!isActive()) {
            throw new IllegalStateException(reservationId + " is not ACTIVE");
        }
        getSession().interrupt(time);
        status = ReservationStatus.WAITING;
    }

    /** Cancels the reservation. An active session is interrupted and its port freed. */
    public void cancel(int time) {
        if (!isCancellable()) {
            throw new IllegalStateException(reservationId + " is already " + status);
        }
        ChargingSession current = getSession();
        if (current != null && current.isInProgress()) {
            current.interrupt(time);
        }
        cancelTime = time;
        status = ReservationStatus.CANCELLED;
    }

    /** Minutes waited before charging first started (until now if it never started). */
    public int getWaitingTime(int currentTime) {
        if (!sessions.isEmpty()) {
            return sessions.get(0).getStartTime() - requestTime;
        }
        if (status == ReservationStatus.CANCELLED) {
            return cancelTime - requestTime;
        }
        return currentTime - requestTime;
    }

    /** Natural order: earliest request first, then the order of creation. */
    @Override
    public int compareTo(Reservation other) {
        if (this.requestTime != other.requestTime) {
            return Integer.compare(this.requestTime, other.requestTime);
        }
        return Integer.compare(this.sequenceNumber, other.sequenceNumber);
    }

    public String getDetails() {
        String text = "Reservation " + reservationId + "\n"
                + "  Vehicle   : " + vehicle.getDescription() + "\n"
                + "  Station   : " + station.getStationId() + " - " + station.getName() + "\n"
                + "  Requested : t=" + requestTime + " min, target "
                + String.format("%.0f", targetChargeLevel) + "%, priority " + priority + "\n"
                + "  Status    : " + status;
        switch (status) {
            case WAITING:
                text += sessions.isEmpty() ? " (waiting for a free port)"
                        : " (port failed, waiting for another port)";
                break;
            case ACTIVE:
                text += " (charging on port " + getSession().getPort().getPortId() + ")";
                break;
            case COMPLETED:
                text += " (finished at t=" + getSession().getEndTime() + " min)";
                break;
            case CANCELLED:
                text += " (cancelled at t=" + cancelTime + " min)";
                break;
            default:
                break;
        }
        for (int i = 0; i < sessions.size(); i++) {
            text += "\n  Session " + (i + 1) + " : " + sessions.get(i);
        }
        return text;
    }

    @Override
    public String toString() {
        return reservationId + " " + vehicle.getVehicleId() + " @" + station.getStationId()
                + " [" + status + ", " + priority + ", t=" + requestTime + "]";
    }
}
