package evcharging.app;

import evcharging.exception.ChargingException;
import evcharging.model.ChargingStation;
import evcharging.model.ElectricVehicle;
import evcharging.model.Priority;
import evcharging.model.Reservation;
import evcharging.service.ChargingManager;
import evcharging.service.ReportGenerator;
import evcharging.strategy.ChargingStrategy;
import evcharging.strategy.FirstComeFirstServedStrategy;
import evcharging.strategy.PriorityBasedStrategy;
import java.util.Arrays;

/**
 * The demonstration scenarios required by the project.
 *
 * Course concepts: static methods (no object needed), arrays and parallel
 * arrays, Arrays.toString, try/catch with several catch blocks, polymorphism
 * (an array of ChargingStrategy holding different implementations).
 */
public class ScenarioRunner {

    public static void runAll() {
        runPortContention();
        runReservationCancellation();
        runStrategyComparison();
        runPortFailure();
    }

    private static void title(String text) {
        System.out.println();
        System.out.println("##########################################################");
        System.out.println("# " + text);
        System.out.println("##########################################################");
    }

    /** Scenario 1: two vehicles, one port. */
    public static void runPortContention() {
        title("SCENARIO 1 - Port contention (2 vehicles, 1 port, FCFS)");
        ChargingManager manager = new ChargingManager(new FirstComeFirstServedStrategy());
        try {
            ChargingStation station = new ChargingStation("S1", "Lac Mall Station");
            station.addPort("P1", 22);
            manager.addStation(station);

            manager.registerVehicles(
                    new ElectricVehicle("EV-101", "Renault Zoe", 52, 15.6, 22),
                    new ElectricVehicle("EV-102", "Peugeot e-208", 50, 10, 11));

            manager.createReservation("EV-101", "S1", 80);
            manager.createReservation("EV-102", "S1", 60);
            System.out.println("Waiting at S1: " + manager.getWaitingReservations("S1"));

            manager.advanceTime(60);
            System.out.println("After 60 min: " + manager.getReservations());
            manager.advanceTime(180);
            System.out.println(new ReportGenerator().generateReport(manager));
        } catch (ChargingException e) {
            System.out.println("Scenario error: " + e.getMessage());
        }
    }

    /** Scenario 2: cancel a waiting reservation and an active one. */
    public static void runReservationCancellation() {
        title("SCENARIO 2 - Reservation cancellation");
        ChargingManager manager = new ChargingManager();
        try {
            ChargingStation station = new ChargingStation("S2", "Tunis Business Park");
            station.addPorts(50);   // varargs with one value: creates port P1
            manager.addStation(station);
            manager.registerVehicles(
                    new ElectricVehicle("EV-201", "Tesla Model 3", 60, 12, 170),
                    new ElectricVehicle("EV-202", "Kia EV6", 77, 20, 230),
                    new ElectricVehicle("EV-203", "Nissan Leaf", 40, 8, 50));

            Reservation a = manager.createReservation("EV-201", "S2", 80);
            Reservation b = manager.createReservation("EV-202", "S2", 80);
            Reservation c = manager.createReservation("EV-203", "S2", 90);

            manager.advanceTime(10);
            System.out.println("\nCancel " + b.getReservationId() + " (waiting):");
            manager.cancelReservation(b.getReservationId());

            System.out.println("\nCancel " + a.getReservationId() + " (charging):");
            manager.cancelReservation(a.getReservationId());
            System.out.println(manager.findReservation(c.getReservationId()).getDetails());

            System.out.println("\nTrying to cancel " + a.getReservationId() + " again...");
            manager.cancelReservation(a.getReservationId());   // throws
        } catch (ChargingException e) {
            System.out.println("Refused as expected -> " + e.getMessage());
        }

        try {
            System.out.println("\nInspecting unknown reservation R999...");
            manager.findReservation("R999");
        } catch (ChargingException e) {
            System.out.println("Refused as expected -> " + e.getMessage());
        } finally {
            System.out.println("Reservations now: " + manager.getReservations());
        }
    }

    /** Scenario 3: same requests, two strategies, compare the order of service. */
    public static void runStrategyComparison() {
        title("SCENARIO 3 - FCFS vs Priority-Based on the same requests");

        // Parallel arrays: index i describes the same vehicle in every array
        String[] ids = {"TAXI-1", "CAR-2", "AMBU-3", "BUS-4"};
        String[] models = {"BYD e6", "VW ID.3", "Mercedes eSprinter", "Karsan e-Jest"};
        double[] chargeKwh = {20, 15, 25, 30};
        Priority[] priorities = {Priority.NORMAL, Priority.LOW, Priority.HIGH, Priority.NORMAL};
        int[] arrivalGap = {0, 2, 3, 4};   // minutes after the previous request

        ChargingStrategy[] strategies = {new FirstComeFirstServedStrategy(), new PriorityBasedStrategy()};
        String[][] serviceOrder = new String[strategies.length][];   // 2D array of results
        double[] averageWait = new double[strategies.length];
        ReportGenerator reportGenerator = new ReportGenerator();

        for (int s = 0; s < strategies.length; s++) {
            System.out.println("\n>>> " + strategies[s].describe());
            ChargingManager manager = new ChargingManager(strategies[s]);
            manager.setVerbose(false);
            try {
                ChargingStation station = new ChargingStation("S3", "Highway Rest Area");
                station.addPort("P1", 50);
                manager.addStation(station);
                for (int i = 0; i < ids.length; i++) {
                    manager.registerVehicle(new ElectricVehicle(ids[i], models[i], 60, chargeKwh[i], 50));
                }
                for (int i = 0; i < ids.length; i++) {
                    if (arrivalGap[i] > 0) {
                        manager.advanceTime(arrivalGap[i]);
                    }
                    manager.createReservation(ids[i], "S3", 70, priorities[i]);
                }
                manager.advanceTime(300);

                serviceOrder[s] = orderOfService(manager);
                averageWait[s] = reportGenerator.getAverageWaitingTime(manager.getReservations());
                for (Reservation r : manager.getReservations()) {
                    System.out.printf("  %-7s %-7s requested t=%-3d started t=%-4d waited %3d min%n",
                            r.getVehicle().getVehicleId(), r.getPriority(), r.getRequestTime(),
                            r.getSession().getStartTime(), r.getWaitingTime(manager.getCurrentTime()));
                }
            } catch (ChargingException e) {
                System.out.println("Scenario error: " + e.getMessage());
            }
        }
        System.out.println();
        for (int s = 0; s < strategies.length; s++) {
            System.out.println("Order with " + strategies[s].getName() + ": "
                    + Arrays.toString(serviceOrder[s])
                    + String.format("  (average wait %.1f min)", averageWait[s]));
        }
    }

    // Vehicles sorted by the time their session started (simple selection sort)
    private static String[] orderOfService(ChargingManager manager) {
        Reservation[] served = manager.getReservations().toArray(new Reservation[0]);
        for (int i = 0; i < served.length - 1; i++) {
            int min = i;
            for (int j = i + 1; j < served.length; j++) {
                if (served[j].getSession().getStartTime() < served[min].getSession().getStartTime()) {
                    min = j;
                }
            }
            Reservation temp = served[i];
            served[i] = served[min];
            served[min] = temp;
        }
        String[] order = new String[served.length];
        for (int i = 0; i < served.length; i++) {
            order[i] = served[i].getVehicle().getVehicleId();
        }
        return order;
    }

    /** Scenario 4: a port breaks during a session, then is repaired. */
    public static void runPortFailure() {
        title("SCENARIO 4 - Port goes out of service during charging, then is repaired");
        ChargingManager manager = new ChargingManager();
        try {
            ChargingStation station = new ChargingStation("S4", "University Campus");
            station.addPorts(22, 7);   // varargs: ports P1 (22 kW) and P2 (7 kW)
            manager.addStation(station);
            manager.registerVehicles(
                    new ElectricVehicle("EV-401", "Hyundai Kona", 64, 10, 11),
                    new ElectricVehicle("EV-402", "Dacia Spring", 27, 5, 7));
            Reservation kona = manager.createReservation("EV-401", "S4", 80);
            manager.createReservation("EV-402", "S4", 100);

            manager.advanceTime(30);
            System.out.println("\nTechnician marks P1 as out of service (P2 is busy).");
            manager.setPortOutOfService("S4", "P1", true);
            System.out.println("Station now: " + station + " -> " + station.getPorts());

            manager.advanceTime(30);
            System.out.println("\nTechnician repairs P1.");
            manager.setPortOutOfService("S4", "P1", false);

            manager.advanceTime(300);
            System.out.println("\n" + kona.getDetails() + "\n");
            System.out.println(new ReportGenerator().generateReport(manager));
        } catch (ChargingException e) {
            System.out.println("Scenario error: " + e.getMessage());
        }
    }
}
