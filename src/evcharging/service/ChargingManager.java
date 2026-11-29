package evcharging.service;

import evcharging.exception.ChargingException;
import evcharging.exception.InvalidReservationException;
import evcharging.exception.ReservationNotFoundException;
import evcharging.exception.StationNotFoundException;
import evcharging.exception.VehicleNotFoundException;
import evcharging.model.ChargingPort;
import evcharging.model.ChargingSession;
import evcharging.model.ChargingStation;
import evcharging.model.ElectricVehicle;
import evcharging.model.PortStatus;
import evcharging.model.Priority;
import evcharging.model.Reservation;
import evcharging.strategy.ChargingStrategy;
import evcharging.strategy.FirstComeFirstServedStrategy;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Central controller: registers vehicles and stations, handles reservations,
 * allocates ports with the selected strategy and runs the simulation clock.
 *
 * Course concepts: aggregation (vehicles, stations, strategy), composition
 * (reservations), polymorphism through the ChargingStrategy interface,
 * method overloading, varargs, ArrayList + Iterator, checked exceptions
 * with "throws".
 */
public class ChargingManager {

    private int currentTime;   // simulation clock in minutes
    private final List<ElectricVehicle> vehicles = new ArrayList<ElectricVehicle>();
    private final List<ChargingStation> stations = new ArrayList<ChargingStation>();
    private final List<Reservation> reservations = new ArrayList<Reservation>();
    private ChargingStrategy strategy;
    private final ChargingCalculator calculator = new ChargingCalculator();
    private final List<String> eventLog = new ArrayList<String>();
    private boolean verbose = true;   // print events to the console

    /** Default constructor: first-come-first-served. */
    public ChargingManager() {
        this(new FirstComeFirstServedStrategy());
    }

    public ChargingManager(ChargingStrategy strategy) {
        if (strategy == null) {
            throw new IllegalArgumentException("Strategy cannot be null");
        }
        this.strategy = strategy;
        this.currentTime = 0;
    }

    // ------------------------------------------------------------ vehicles & stations

    public void registerVehicle(ElectricVehicle vehicle) throws ChargingException {
        if (vehicle == null) {
            throw new IllegalArgumentException("Vehicle cannot be null");
        }
        if (vehicles.contains(vehicle)) {   // contains() uses Vehicle.equals()
            throw new ChargingException("Vehicle " + vehicle.getVehicleId() + " is already registered");
        }
        vehicles.add(vehicle);
        log("Registered vehicle " + vehicle.getDescription());
    }

    /** Varargs: register any number of vehicles in one call. */
    public void registerVehicles(ElectricVehicle... newVehicles) throws ChargingException {
        for (ElectricVehicle v : newVehicles) {
            registerVehicle(v);
        }
    }

    public void addStation(ChargingStation station) throws ChargingException {
        if (station == null) {
            throw new IllegalArgumentException("Station cannot be null");
        }
        for (ChargingStation s : stations) {
            if (s.getStationId().equals(station.getStationId())) {
                throw new ChargingException("Station " + station.getStationId() + " already exists");
            }
        }
        stations.add(station);
        log("Added station " + station);
    }

    public ElectricVehicle findVehicle(String vehicleId) throws VehicleNotFoundException {
        for (ElectricVehicle v : vehicles) {
            if (v.getVehicleId().equalsIgnoreCase(vehicleId.trim())) {
                return v;
            }
        }
        throw new VehicleNotFoundException(vehicleId);
    }

    public ChargingStation findStation(String stationId) throws StationNotFoundException {
        for (ChargingStation s : stations) {
            if (s.getStationId().equalsIgnoreCase(stationId.trim())) {
                return s;
            }
        }
        throw new StationNotFoundException(stationId);
    }

    // ------------------------------------------------------------ ports
    // Changes to port supply go through the manager so that waiting vehicles
    // are served at once, exactly like changes to demand (reservations).

    /** Adds a port to a station; a waiting vehicle gets it immediately. */
    public ChargingPort addPort(String stationId, String portId, double powerKw)
            throws StationNotFoundException {
        ChargingStation station = findStation(stationId);
        ChargingPort port = station.addPort(portId, powerKw);
        log("Port " + port + " added to " + station.getStationId());
        allocatePorts();
        return port;
    }

    /**
     * Puts a port out of service (true) or repairs it (false).
     * A session running on a failing port is interrupted at once and its
     * reservation goes back to the queue, keeping its place. A repaired port
     * is given to the next waiting vehicle at once.
     */
    public void setPortOutOfService(String stationId, String portId, boolean outOfService)
            throws ChargingException {
        ChargingStation station = findStation(stationId);
        ChargingPort port = station.findPort(portId);
        if (port == null) {
            throw new ChargingException("No port '" + portId + "' in station " + station.getStationId());
        }
        if (outOfService) {
            port.setOutOfService(true);
            log("Port " + station.getStationId() + "/" + port.getPortId() + " is out of service");
            Reservation affected = findActiveReservationOn(port);
            if (affected != null) {
                handlePortFailure(affected);
            }
        } else {
            port.setOutOfService(false);
            log("Port " + station.getStationId() + "/" + port.getPortId() + " repaired, now "
                    + port.getStatus());
        }
        allocatePorts();
    }

    // The active reservation charging on this port, or null
    private Reservation findActiveReservationOn(ChargingPort port) {
        for (Reservation r : reservations) {
            if (r.isActive() && r.getSession().getPort() == port) {
                return r;
            }
        }
        return null;
    }

    // Interrupts the session on a failed port and puts the reservation back in the queue
    private void handlePortFailure(Reservation r) {
        r.requeue(currentTime);
        log("Session of " + r.getVehicle().getVehicleId() + " interrupted at "
                + String.format("%.1f", r.getVehicle().getChargeLevel()) + "%: "
                + r.getReservationId() + " is back in the queue (keeps its place from t="
                + r.getRequestTime() + ")");
    }

    public void setStrategy(ChargingStrategy strategy) {
        if (strategy == null) {
            throw new IllegalArgumentException("Strategy cannot be null");
        }
        this.strategy = strategy;
        log("Allocation strategy set to " + strategy.getName());
    }

    public ChargingStrategy getStrategy() {
        return strategy;
    }

    // ------------------------------------------------------------ reservations

    /** Overloaded version: priority NORMAL. */
    public Reservation createReservation(String vehicleId, String stationId, double target)
            throws ChargingException {
        return createReservation(vehicleId, stationId, target, Priority.NORMAL);
    }

    public Reservation createReservation(String vehicleId, String stationId, double target,
                                         Priority priority) throws ChargingException {
        ElectricVehicle vehicle = findVehicle(vehicleId);
        ChargingStation station = findStation(stationId);

        if (target <= 0 || target > 100) {
            throw new InvalidReservationException("Target must be between 1 and 100 %, got " + target);
        }
        if (vehicle.getChargeLevel() >= target) {
            throw new InvalidReservationException(vehicle.getVehicleId() + " is already at "
                    + String.format("%.1f", vehicle.getChargeLevel()) + "% (target " + target + "%)");
        }
        for (Reservation r : reservations) {
            if (r.getVehicle().equals(vehicle) && (r.isWaiting() || r.isActive())) {
                throw new InvalidReservationException(vehicle.getVehicleId()
                        + " already has an open reservation (" + r.getReservationId() + ")");
            }
        }
        if (station.getPortCount() == 0) {
            throw new InvalidReservationException("Station " + station.getStationId() + " has no ports");
        }

        Reservation reservation = new Reservation(vehicle, station, currentTime, target, priority);
        reservations.add(reservation);
        log("Reservation " + reservation.getReservationId() + " created: " + vehicle.getVehicleId()
                + " at " + station.getStationId() + ", target " + String.format("%.0f", target)
                + "%, priority " + priority);

        allocatePorts();   // a free port is assigned immediately
        if (reservation.isWaiting()) {
            log("No free port at " + station.getStationId() + ": " + vehicle.getVehicleId()
                    + " is waiting (" + getWaitingReservations(station.getStationId()).size()
                    + " in queue)");
        }
        return reservation;
    }

    public void cancelReservation(String reservationId) throws ChargingException {
        Reservation reservation = findReservation(reservationId);
        if (!reservation.isCancellable()) {
            throw new InvalidReservationException("Reservation " + reservation.getReservationId()
                    + " cannot be cancelled because it is " + reservation.getStatus());
        }
        boolean wasCharging = reservation.isActive();
        reservation.cancel(currentTime);
        log("Reservation " + reservation.getReservationId() + " cancelled"
                + (wasCharging ? " (charging interrupted, port released)" : " (removed from queue)"));
        allocatePorts();   // the freed port can go to the next vehicle
    }

    public Reservation findReservation(String reservationId) throws ReservationNotFoundException {
        for (Reservation r : reservations) {
            if (r.getReservationId().equalsIgnoreCase(reservationId.trim())) {
                return r;
            }
        }
        throw new ReservationNotFoundException(reservationId);
    }

    public List<Reservation> getWaitingReservations(String stationId) {
        List<Reservation> waiting = new ArrayList<Reservation>();
        for (Reservation r : reservations) {
            if (r.isWaiting() && r.getStation().getStationId().equalsIgnoreCase(stationId)) {
                waiting.add(r);
            }
        }
        return waiting;
    }

    // ------------------------------------------------------------ simulation

    /** Moves the clock forward minute by minute, charging every active session. */
    public void advanceTime(int minutes) {
        if (minutes <= 0) {
            throw new IllegalArgumentException("Minutes must be positive");
        }
        allocatePorts();   // picks up any port change made directly on a station
        for (int i = 0; i < minutes; i++) {
            currentTime++;
            for (Reservation r : reservations) {
                if (r.isActive()) {
                    updateSession(r);
                }
            }
            allocatePorts();
        }
    }

    // One minute of charging for one active reservation
    private void updateSession(Reservation r) {
        ChargingSession session = r.getSession();
        ChargingPort port = session.getPort();
        ElectricVehicle vehicle = r.getVehicle();

        // Safety net: the port was broken directly on the station, not through the manager
        if (port.getStatus() == PortStatus.OUT_OF_SERVICE) {
            log("Port " + port.getPortId() + " went out of service");
            handlePortFailure(r);
            return;
        }

        double energy = calculator.calculateEnergy(vehicle, port, r.getTargetChargeLevel(), 1);
        session.addProgress(energy, 1);

        if (vehicle.getChargeLevel() >= r.getTargetChargeLevel() - 0.0001) {
            r.complete(currentTime);
            log(vehicle.getVehicleId() + " reached " + String.format("%.1f", vehicle.getChargeLevel())
                    + "% on " + r.getStation().getStationId() + "/" + port.getPortId()
                    + " (" + String.format("%.2f", session.getEnergyDeliveredKwh()) + " kWh in "
                    + session.getDurationMinutes(currentTime) + " min). Port released.");
        }
    }

    /** Gives every free port to the reservation chosen by the current strategy. */
    private void allocatePorts() {
        for (ChargingStation station : stations) {
            List<Reservation> waiting = getWaitingReservations(station.getStationId());
            Iterator<ChargingPort> freePorts = station.getAvailablePorts().iterator();

            while (freePorts.hasNext() && !waiting.isEmpty()) {
                ChargingPort port = freePorts.next();
                Reservation next = strategy.selectNext(waiting);   // polymorphic call
                boolean resuming = next.getSession() != null;      // charged before, port failed
                next.startSession(port, currentTime);
                waiting.remove(next);
                log(strategy.getName() + " assigned " + station.getStationId() + "/" + port.getPortId()
                        + " to " + next.getVehicle().getVehicleId() + " (" + next.getReservationId()
                        + (resuming ? ", resumes charging" : ", waited " + next.getWaitingTime(currentTime) + " min")
                        + ", about " + calculator.estimateMinutesToTarget(next.getVehicle(), port,
                                next.getTargetChargeLevel()) + " min to target)");
            }
        }
    }

    // ------------------------------------------------------------ getters

    public List<ChargingStation> getStations() {
        return new ArrayList<ChargingStation>(stations);
    }

    public List<ElectricVehicle> getVehicles() {
        return new ArrayList<ElectricVehicle>(vehicles);
    }

    public List<Reservation> getReservations() {
        return new ArrayList<Reservation>(reservations);
    }

    public int getCurrentTime() {
        return currentTime;
    }

    public ChargingCalculator getCalculator() {
        return calculator;
    }

    public List<String> getEventLog() {
        return new ArrayList<String>(eventLog);
    }

    public void setVerbose(boolean verbose) {
        this.verbose = verbose;
    }

    private void log(String message) {
        String line = "[t=" + currentTime + " min] " + message;
        eventLog.add(line);
        if (verbose) {
            System.out.println(line);
        }
    }
}
