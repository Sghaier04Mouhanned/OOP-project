package evcharging.model;

/**
 * A vehicle with a battery that can be charged.
 *
 * Course concepts: inheritance (extends + super), constructor overloading
 * with this(...), setters that validate input, method overriding,
 * Math class, throwing IllegalArgumentException.
 */
public class ElectricVehicle extends Vehicle {

    private double batteryCapacityKwh;
    private double currentChargeKwh;
    private double maxChargingPowerKw;

    /** Full constructor. */
    public ElectricVehicle(String vehicleId, String model, double batteryCapacityKwh,
                           double currentChargeKwh, double maxChargingPowerKw) {
        super(vehicleId, model);   // must be the first statement
        if (batteryCapacityKwh <= 0) {
            throw new IllegalArgumentException("Battery capacity must be positive");
        }
        this.batteryCapacityKwh = batteryCapacityKwh;
        setCurrentChargeKwh(currentChargeKwh);
        setMaxChargingPowerKw(maxChargingPowerKw);
    }

    /** Overloaded constructor: the battery starts empty. */
    public ElectricVehicle(String vehicleId, String model, double batteryCapacityKwh,
                           double maxChargingPowerKw) {
        this(vehicleId, model, batteryCapacityKwh, 0.0, maxChargingPowerKw);
    }

    public double getBatteryCapacityKwh() {
        return batteryCapacityKwh;
    }

    public double getCurrentChargeKwh() {
        return currentChargeKwh;
    }

    public void setCurrentChargeKwh(double currentChargeKwh) {
        if (currentChargeKwh < 0 || currentChargeKwh > batteryCapacityKwh) {
            throw new IllegalArgumentException(
                    "Charge must be between 0 and " + batteryCapacityKwh + " kWh");
        }
        this.currentChargeKwh = currentChargeKwh;
    }

    public double getMaxChargingPowerKw() {
        return maxChargingPowerKw;
    }

    public void setMaxChargingPowerKw(double maxChargingPowerKw) {
        if (maxChargingPowerKw <= 0) {
            throw new IllegalArgumentException("Max charging power must be positive");
        }
        this.maxChargingPowerKw = maxChargingPowerKw;
    }

    /** State of charge as a percentage (0 - 100). */
    public double getChargeLevel() {
        return currentChargeKwh / batteryCapacityKwh * 100.0;
    }

    /** Adds energy to the battery. The battery can never go above its capacity. */
    public void charge(double energyKwh) {
        if (energyKwh < 0) {
            throw new IllegalArgumentException("Energy cannot be negative");
        }
        currentChargeKwh = Math.min(batteryCapacityKwh, currentChargeKwh + energyKwh);
    }

    /** Energy still missing to reach the given charge level (in %). */
    public double getEnergyNeededFor(double targetChargeLevel) {
        double targetKwh = batteryCapacityKwh * targetChargeLevel / 100.0;
        return Math.max(0.0, targetKwh - currentChargeKwh);
    }

    public boolean isFullyCharged() {
        return currentChargeKwh >= batteryCapacityKwh;
    }

    @Override
    public String getDescription() {
        return getVehicleId() + " (" + getModel() + ", "
                + String.format("%.1f", getChargeLevel()) + "% of "
                + String.format("%.0f", batteryCapacityKwh) + " kWh, max "
                + String.format("%.0f", maxChargingPowerKw) + " kW)";
    }
}
