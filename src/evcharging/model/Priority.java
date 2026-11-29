package evcharging.model;

/**
 * Importance of a reservation. The order matters: LOW < NORMAL < HIGH,
 * so compareTo() can be used to find the most urgent request.
 */
public enum Priority {
    LOW,
    NORMAL,
    HIGH
}
