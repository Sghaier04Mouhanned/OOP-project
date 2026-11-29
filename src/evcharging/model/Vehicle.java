package evcharging.model;

/**
 * Base class for every vehicle known to the system.
 *
 * Course concepts: abstract class, abstract method, encapsulation (private
 * fields + getters/setters), protected constructor, final method,
 * overriding Object methods (equals, hashCode, toString).
 */
public abstract class Vehicle {

    private final String vehicleId;   // identity never changes after creation
    private String model;

    // protected: only subclasses can call it (an abstract class cannot be instantiated anyway)
    protected Vehicle(String vehicleId, String model) {
        if (vehicleId == null || vehicleId.trim().isEmpty()) {
            throw new IllegalArgumentException("Vehicle id cannot be empty");
        }
        this.vehicleId = vehicleId.trim().toUpperCase();
        setModel(model);
    }

    // final: subclasses may not change how a vehicle is identified
    public final String getVehicleId() {
        return vehicleId;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        if (model == null || model.trim().isEmpty()) {
            throw new IllegalArgumentException("Model cannot be empty");
        }
        this.model = model.trim();
    }

    /** Each concrete vehicle type describes itself differently. */
    public abstract String getDescription();

    /** Two vehicles are the same vehicle when they have the same id. */
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o instanceof Vehicle) {
            return vehicleId.equals(((Vehicle) o).vehicleId);
        }
        return false;
    }

    @Override
    public int hashCode() {
        return vehicleId.hashCode();
    }

    @Override
    public String toString() {
        return getDescription();   // polymorphic call: runs the subclass version
    }
}
