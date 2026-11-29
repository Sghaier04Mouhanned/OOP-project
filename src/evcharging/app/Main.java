package evcharging.app;

import evcharging.exception.ChargingException;
import evcharging.model.ChargingStation;
import evcharging.model.ElectricVehicle;
import evcharging.service.ChargingManager;
import java.util.Locale;
import java.util.Scanner;

/**
 * Entry point.
 *   java -cp out evcharging.app.Main          -> interactive menu (with sample data)
 *   java -cp out evcharging.app.Main demo     -> runs the 4 demo scenarios
 */
public class Main {

    public static void main(String[] args) {
        // Print decimals with a point (40.0%) on every computer, not 40,0% on French/Arabic settings
        Locale.setDefault(Locale.US);

        if (args.length > 0 && args[0].equalsIgnoreCase("demo")) {
            ScenarioRunner.runAll();
            return;
        }

        Scanner scanner = new Scanner(System.in);
        try {
            ChargingManager manager = new ChargingManager();
            loadSampleData(manager);
            new ConsoleMenu(scanner, manager).run();
        } catch (ChargingException e) {
            System.out.println("Could not start: " + e.getMessage());
        } finally {
            scanner.close();   // always release the input stream
        }
    }

    /** A small starting set so the menu can be tried right away. */
    private static void loadSampleData(ChargingManager manager) throws ChargingException {
        System.out.println("Loading sample data...");
        ChargingStation downtown = new ChargingStation("S1", "Downtown Hub");
        downtown.addPort("P1", 50);
        downtown.addPort("P2", 22);
        ChargingStation campus = new ChargingStation("S2", "TBS Campus");
        campus.addPorts(11);
        manager.addStation(downtown);
        manager.addStation(campus);
        manager.registerVehicles(
                new ElectricVehicle("EV-001", "Tesla Model 3", 60, 18, 170),
                new ElectricVehicle("EV-002", "Renault Zoe", 52, 10, 22),
                new ElectricVehicle("EV-003", "Kia Niro EV", 64, 32, 77));
    }
}
