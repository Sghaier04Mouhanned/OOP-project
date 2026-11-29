package evcharging.service;

import evcharging.model.ChargingPort;
import evcharging.model.ElectricVehicle;

/**
 * All charging maths in one place, kept apart from allocation and station logic.
 *
 * Course concepts: final class (cannot be extended), static final constant,
 * Math.min / Math.max.
 */
public final class ChargingCalculator {

    /** Share of the grid energy that actually ends up in the battery. */
    public static final double EFFICIENCY = 0.95;

    /** The slower side limits the power: the car or the port. */
    public double getChargingPower(ElectricVehicle v, ChargingPort p) {
        return Math.min(v.getMaxChargingPowerKw(), p.getMaxPowerKw());
    }

    /**
     * Energy (kWh) delivered during the given minutes, never more than what is
     * still needed to reach the target charge level (%).
     */
    public double calculateEnergy(ElectricVehicle v, ChargingPort p, double target, int minutes) {
        if (minutes <= 0) {
            return 0.0;
        }
        double possible = getChargingPower(v, p) * (minutes / 60.0) * EFFICIENCY;
        double needed = v.getEnergyNeededFor(target);
        return Math.max(0.0, Math.min(possible, needed));
    }

    /** Estimated minutes to reach the target (rounded up). */
    public int estimateMinutesToTarget(ElectricVehicle v, ChargingPort p, double target) {
        double needed = v.getEnergyNeededFor(target);
        double kwhPerMinute = getChargingPower(v, p) * EFFICIENCY / 60.0;
        return (int) Math.ceil(needed / kwhPerMinute);
    }
}
