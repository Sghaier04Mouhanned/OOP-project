package evcharging.strategy;

import evcharging.model.Reservation;
import java.util.List;

/** Serves the highest priority first; equal priorities are served in arrival order. */
public class PriorityBasedStrategy implements ChargingStrategy {

    @Override
    public String getName() {
        return "Priority-Based";
    }

    @Override
    public Reservation selectNext(List<Reservation> waiting) {
        Reservation best = null;
        for (Reservation r : waiting) {
            if (best == null) {
                best = r;
            } else {
                int cmp = r.getPriority().compareTo(best.getPriority());   // enum order LOW < NORMAL < HIGH
                if (cmp > 0 || (cmp == 0 && r.compareTo(best) < 0)) {
                    best = r;
                }
            }
        }
        return best;
    }

    @Override
    public String describe() {
        return getName() + ": HIGH before NORMAL before LOW, then arrival order"
                + " (urgent vehicles first, LOW requests may wait long)";
    }
}
