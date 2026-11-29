package evcharging.strategy;

import evcharging.model.Reservation;
import java.util.List;

/**
 * Decides which waiting reservation gets the next free port.
 *
 * Course concepts: interface (contract), default method (Java 8),
 * static method in an interface, String methods (trim, equalsIgnoreCase).
 * To add a new policy, write a class that implements this interface.
 */
public interface ChargingStrategy {

    String getName();

    /** Returns the reservation to serve next, or null if the list is empty. */
    Reservation selectNext(List<Reservation> waiting);

    /** Default method: classes get it for free and may override it. */
    default String describe() {
        return getName() + " strategy";
    }

    /** Static factory method, called as ChargingStrategy.fromName("priority"). */
    static ChargingStrategy fromName(String name) {
        if (name == null) {
            throw new IllegalArgumentException("Strategy name is required");
        }
        String n = name.trim();
        if (n.equalsIgnoreCase("fcfs") || n.equalsIgnoreCase("first-come-first-served")) {
            return new FirstComeFirstServedStrategy();
        }
        if (n.equalsIgnoreCase("priority") || n.equalsIgnoreCase("priority-based")) {
            return new PriorityBasedStrategy();
        }
        throw new IllegalArgumentException("Unknown strategy: " + name);
    }
}
