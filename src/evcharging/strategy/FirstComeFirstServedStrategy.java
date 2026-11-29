package evcharging.strategy;

import evcharging.model.Reservation;
import java.util.List;

/** Serves vehicles in the order they asked for a port. */
public class FirstComeFirstServedStrategy implements ChargingStrategy {

    @Override
    public String getName() {
        return "First-Come-First-Served";
    }

    @Override
    public Reservation selectNext(List<Reservation> waiting) {
        Reservation first = null;
        for (Reservation r : waiting) {
            // compareTo comes from Comparable<Reservation>: earliest request is "smallest"
            if (first == null || r.compareTo(first) < 0) {
                first = r;
            }
        }
        return first;
    }

    @Override
    public String describe() {
        return getName() + ": the earliest request gets the next free port (fair, no starvation)";
    }
}
