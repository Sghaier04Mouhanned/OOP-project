package evcharging.model;

import java.util.ArrayList;
import java.util.List;

/**
 * A charging station that owns its ports.
 *
 * Course concepts: composition (ports are created here and live only inside
 * the station), ArrayList with generics, varargs, returning a copy of a list
 * to protect encapsulation.
 */
public class ChargingStation {

    private final String stationId;
    private String name;
    private final List<ChargingPort> ports = new ArrayList<ChargingPort>();

    public ChargingStation(String stationId, String name) {
        if (stationId == null || stationId.trim().isEmpty()) {
            throw new IllegalArgumentException("Station id cannot be empty");
        }
        this.stationId = stationId.trim().toUpperCase();
        setName(name);
    }

    public String getStationId() {
        return stationId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Station name cannot be empty");
        }
        this.name = name.trim();
    }

    /** Creates a new port inside this station (composition). */
    public ChargingPort addPort(String portId, double powerKw) {
        if (findPort(portId) != null) {
            throw new IllegalArgumentException("Port " + portId + " already exists in " + stationId);
        }
        ChargingPort port = new ChargingPort(portId, powerKw);
        ports.add(port);
        return port;
    }

    /** Varargs: adds several ports at once, named P1, P2, ... */
    public void addPorts(double... powersKw) {
        for (double power : powersKw) {
            addPort("P" + (ports.size() + 1), power);
        }
    }

    /** Returns a copy so other classes cannot add or remove ports directly. */
    public List<ChargingPort> getPorts() {
        return new ArrayList<ChargingPort>(ports);
    }

    public List<ChargingPort> getAvailablePorts() {
        List<ChargingPort> available = new ArrayList<ChargingPort>();
        for (ChargingPort port : ports) {
            if (port.isAvailable()) {
                available.add(port);
            }
        }
        return available;
    }

    /** Returns the port with the given id, or null if it does not exist. */
    public ChargingPort findPort(String portId) {
        if (portId == null) {
            return null;
        }
        for (ChargingPort port : ports) {
            if (port.getPortId().equalsIgnoreCase(portId.trim())) {
                return port;
            }
        }
        return null;
    }

    public int getPortCount() {
        return ports.size();
    }

    public int getTotalOccupiedMinutes() {
        int total = 0;
        for (ChargingPort port : ports) {
            total += port.getOccupiedMinutes();
        }
        return total;
    }

    @Override
    public String toString() {
        return stationId + " - " + name + " (" + getAvailablePorts().size() + "/"
                + ports.size() + " ports available)";
    }
}
