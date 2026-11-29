package evcharging.app;

import evcharging.exception.ChargingException;
import evcharging.exception.InputCancelledException;
import evcharging.exception.ReservationNotFoundException;
import evcharging.exception.StationNotFoundException;
import evcharging.exception.VehicleNotFoundException;
import evcharging.model.ChargingPort;
import evcharging.model.ChargingStation;
import evcharging.model.ElectricVehicle;
import evcharging.model.Priority;
import evcharging.model.Reservation;
import evcharging.service.ChargingManager;
import evcharging.service.ReportGenerator;
import evcharging.strategy.ChargingStrategy;
import java.io.FileNotFoundException;
import java.util.List;
import java.util.Scanner;

/**
 * Interactive text menu. Every answer is checked as soon as it is typed:
 * a wrong or empty answer is explained and the same question is asked again.
 * Typing "x" at any question cancels the current action.
 *
 * Course concepts: Scanner input, switch statement, do-while and while loops,
 * Integer.parseInt / Double.parseDouble, try/catch inside loops,
 * custom exceptions, String methods.
 */
public class ConsoleMenu {

    private static final String CANCEL = "x";

    private final Scanner scanner;
    private final ChargingManager manager;
    private final ReportGenerator reportGenerator = new ReportGenerator();

    public ConsoleMenu(Scanner scanner, ChargingManager manager) {
        this.scanner = scanner;
        this.manager = manager;
    }

    public void run() {
        int choice;
        do {
            showMenu();
            choice = readMenuChoice();
            if (choice != 0) {
                System.out.println("(type " + CANCEL + " at any question to cancel)");
            }
            try {
                handleChoice(choice);
            } catch (InputCancelledException e) {
                System.out.println("Cancelled, back to the menu.");
            } catch (ChargingException e) {           // safety net: input is checked before this
                System.out.println("Error: " + e.getMessage());
            } catch (IllegalArgumentException | IllegalStateException e) {
                System.out.println("Invalid input: " + e.getMessage());
            }
        } while (choice != 0);
    }

    private void showMenu() {
        System.out.println();
        System.out.println("===== Smart EV Charging (t = " + manager.getCurrentTime() + " min, "
                + manager.getStrategy().getName() + ") =====");
        System.out.println(" 1. Register vehicle          8. Advance simulation time");
        System.out.println(" 2. Add station               9. Change allocation strategy");
        System.out.println(" 3. Add port to station      10. Put port out of service / repair");
        System.out.println(" 4. Create reservation       11. Show report");
        System.out.println(" 5. Cancel reservation       12. Save report to file");
        System.out.println(" 6. Inspect reservation      13. List vehicles and stations");
        System.out.println(" 7. Show waiting queue        0. Exit");
    }

    private void handleChoice(int choice) throws ChargingException, InputCancelledException {
        switch (choice) {
            case 1:
                registerVehicle();
                break;
            case 2:
                addStation();
                break;
            case 3:
                addPort();
                break;
            case 4:
                createReservation();
                break;
            case 5:
                cancelReservation();
                break;
            case 6:
                System.out.println(askReservation("Reservation id: ").getDetails());
                break;
            case 7:
                showWaitingQueue();
                break;
            case 8:
                manager.advanceTime(askInt("Minutes to simulate (1-10000): ", 1, 10000));
                break;
            case 9:
                changeStrategy();
                break;
            case 10:
                togglePort();
                break;
            case 11:
                System.out.println(reportGenerator.generateReport(manager));
                break;
            case 12:
                saveReport();
                break;
            case 13:
                listAll();
                break;
            case 0:
                System.out.println("Goodbye!");
                break;
            default:
                break;   // cannot happen: readMenuChoice only accepts 0-13
        }
    }

    // ------------------------------------------------------------ actions

    private void registerVehicle() throws ChargingException, InputCancelledException {
        String id = askNewVehicleId();
        String model = askNonEmpty("Model: ");
        double capacity = askDouble("Battery capacity in kWh (1-300): ", 1, 300);
        double level = askDouble("Current charge level in % (0-100): ", 0, 100);
        double power = askDouble("Max charging power in kW (1-400): ", 1, 400);
        manager.registerVehicle(new ElectricVehicle(id, model, capacity, capacity * level / 100.0, power));
    }

    private void addStation() throws ChargingException, InputCancelledException {
        String id = askNewStationId();
        String name = askNonEmpty("Station name: ");
        int count = askInt("Number of ports (1-10): ", 1, 10);
        ChargingStation station = new ChargingStation(id, name);
        for (int i = 1; i <= count; i++) {
            station.addPort("P" + i, askDouble("Power of port P" + i + " in kW (1-400): ", 1, 400));
        }
        manager.addStation(station);   // added only once it is complete
        System.out.println("Ports: " + station.getPorts());
    }

    private void addPort() throws ChargingException, InputCancelledException {
        ChargingStation station = askStation("Station id: ");
        String portId;
        while (true) {
            portId = askNonEmpty("New port id (e.g. P3): ");
            if (station.findPort(portId) == null) {
                break;
            }
            System.out.println("Port " + portId.toUpperCase() + " already exists in "
                    + station.getStationId() + ". Ports: " + station.getPorts());
        }
        double power = askDouble("Port power in kW (1-400): ", 1, 400);
        // through the manager, so a waiting vehicle gets the new port immediately
        manager.addPort(station.getStationId(), portId, power);
    }

    private void createReservation() throws ChargingException, InputCancelledException {
        ElectricVehicle vehicle;
        while (true) {
            vehicle = askVehicle("Vehicle id: ");
            Reservation open = findOpenReservation(vehicle);
            if (open == null) {
                break;
            }
            System.out.println(vehicle.getVehicleId() + " already has an open reservation ("
                    + open.getReservationId() + ", " + open.getStatus() + "). Choose another vehicle.");
        }

        ChargingStation station;
        while (true) {
            station = askStation("Station id: ");
            if (station.getPortCount() > 0) {
                break;
            }
            System.out.println(station.getStationId() + " has no ports yet. Choose another station.");
        }

        double level = vehicle.getChargeLevel();
        String current = String.format("%.1f", level);
        double target;
        while (true) {
            target = askDouble("Target charge level in % (above " + current + ", max 100): ", 1, 100);
            if (target > level) {
                break;
            }
            System.out.println("The battery is already at " + current + "%. Enter a higher target.");
        }

        Priority priority = askPriority();
        Reservation r = manager.createReservation(vehicle.getVehicleId(), station.getStationId(),
                target, priority);
        System.out.println(r.getDetails());
    }

    private void cancelReservation() throws ChargingException, InputCancelledException {
        if (openReservationIds().equals("none")) {
            System.out.println("There is no waiting or active reservation to cancel.");
            return;
        }
        System.out.println("Open reservations: " + openReservationIds());
        Reservation r;
        while (true) {
            r = findReservationQuietly(askNonEmpty("Reservation id to cancel: "));
            if (r == null) {
                System.out.println("No reservation with that id. Open reservations: " + openReservationIds());
                continue;
            }
            if (r.isCancellable()) {
                break;
            }
            System.out.println(r.getReservationId() + " is " + r.getStatus()
                    + " and cannot be cancelled. Open reservations: " + openReservationIds());
        }
        manager.cancelReservation(r.getReservationId());
    }

    private void showWaitingQueue() throws InputCancelledException {
        ChargingStation station = askStation("Station id: ");
        List<Reservation> waiting = manager.getWaitingReservations(station.getStationId());
        if (waiting.isEmpty()) {
            System.out.println("Nobody is waiting at " + station.getStationId() + ".");
            return;
        }
        Reservation next = manager.getStrategy().selectNext(waiting);
        System.out.println("Waiting at " + station.getStationId() + " - " + station.getName() + ":");
        for (Reservation r : waiting) {
            System.out.printf("  %-4s %-8s %-6s requested t=%-4d waiting %3d min%s%n",
                    r.getReservationId(), r.getVehicle().getVehicleId(), r.getPriority(),
                    r.getRequestTime(), r.getWaitingTime(manager.getCurrentTime()),
                    (r == next) ? "   <- next (" + manager.getStrategy().getName() + ")" : "");
        }
    }

    private void changeStrategy() throws InputCancelledException {
        while (true) {
            String name = askNonEmpty("Strategy (fcfs / priority): ");
            try {
                ChargingStrategy strategy = ChargingStrategy.fromName(name);
                manager.setStrategy(strategy);
                System.out.println(strategy.describe());
                return;
            } catch (IllegalArgumentException e) {
                System.out.println("Unknown strategy '" + name + "'. Type fcfs or priority.");
            }
        }
    }

    private void togglePort() throws ChargingException, InputCancelledException {
        ChargingStation station = askStation("Station id: ");
        System.out.println("Ports: " + station.getPorts());
        ChargingPort port;
        while (true) {
            port = station.findPort(askNonEmpty("Port id: "));
            if (port != null) {
                break;
            }
            System.out.println("No such port in " + station.getStationId() + ". Ports: " + station.getPorts());
        }
        boolean broken = askYesNo("Put out of service? (y = broken, n = repaired): ");
        // through the manager: a running session is moved or re-queued, a repaired port is reused at once
        manager.setPortOutOfService(station.getStationId(), port.getPortId(), broken);
        System.out.println("Port " + port.getPortId() + " is now " + port.getStatus());
    }

    private void saveReport() throws InputCancelledException {
        while (true) {
            String fileName = askNonEmpty("File name (e.g. report.txt): ");
            try {
                reportGenerator.saveReport(manager, fileName);
                System.out.println("Report saved to " + fileName);
                return;
            } catch (FileNotFoundException e) {
                System.out.println("Cannot write '" + fileName + "' (" + e.getMessage() + "). Try another name.");
            }
        }
    }

    private void listAll() {
        List<ElectricVehicle> vehicles = manager.getVehicles();
        System.out.println("Vehicles (" + vehicles.size() + "):");
        for (ElectricVehicle v : vehicles) {
            System.out.println("  " + v);   // toString() -> getDescription()
        }

        List<ChargingStation> stations = manager.getStations();
        System.out.println("\nStations (" + stations.size() + "):");
        for (ChargingStation s : stations) {
            System.out.println("  " + s);
            for (ChargingPort p : s.getPorts()) {
                System.out.println("      " + p);
            }
        }

        List<Reservation> reservations = manager.getReservations();
        System.out.println("\nReservations (" + reservations.size() + "):");
        if (reservations.isEmpty()) {
            System.out.println("  none yet");
        }
        for (Reservation r : reservations) {
            System.out.printf("  %-4s %-8s at %-4s %-9s %-6s target %3.0f%%%n",
                    r.getReservationId(), r.getVehicle().getVehicleId(), r.getStation().getStationId(),
                    r.getStatus(), r.getPriority(), r.getTargetChargeLevel());
        }
    }

    // ------------------------------------------------------------ validated questions

    /** Reads one trimmed line; "x" cancels the whole action. */
    private String ask(String prompt) throws InputCancelledException {
        System.out.print(prompt);
        if (!scanner.hasNextLine()) {          // input ended (Ctrl+Z / Ctrl+D / end of file)
            System.out.println();
            throw new InputCancelledException();
        }
        String answer = scanner.nextLine().trim();
        if (answer.equalsIgnoreCase(CANCEL)) {
            throw new InputCancelledException();
        }
        return answer;
    }

    private String askNonEmpty(String prompt) throws InputCancelledException {
        while (true) {
            String answer = ask(prompt);
            if (!answer.isEmpty()) {
                return answer;
            }
            System.out.println("This field cannot be empty.");
        }
    }

    private int askInt(String prompt, int min, int max) throws InputCancelledException {
        while (true) {
            String answer = askNonEmpty(prompt);
            try {
                int value = Integer.parseInt(answer);
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("Enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                System.out.println("'" + answer + "' is not a whole number.");
            }
        }
    }

    private double askDouble(String prompt, double min, double max) throws InputCancelledException {
        while (true) {
            String answer = askNonEmpty(prompt);
            try {
                double value = Double.parseDouble(answer.replace(',', '.'));   // accept 52,5 and 52.5
                if (value >= min && value <= max) {
                    return value;
                }
                System.out.println("Enter a value between " + format(min) + " and " + format(max) + ".");
            } catch (NumberFormatException e) {
                System.out.println("'" + answer + "' is not a number.");
            }
        }
    }

    private boolean askYesNo(String prompt) throws InputCancelledException {
        while (true) {
            String answer = askNonEmpty(prompt);
            if (answer.equalsIgnoreCase("y") || answer.equalsIgnoreCase("yes")) {
                return true;
            }
            if (answer.equalsIgnoreCase("n") || answer.equalsIgnoreCase("no")) {
                return false;
            }
            System.out.println("Answer y or n.");
        }
    }

    private Priority askPriority() throws InputCancelledException {
        while (true) {
            String answer = ask("Priority (LOW / NORMAL / HIGH, empty = NORMAL): ");
            if (answer.isEmpty()) {
                return Priority.NORMAL;
            }
            try {
                return Priority.valueOf(answer.toUpperCase());
            } catch (IllegalArgumentException e) {
                System.out.println("'" + answer + "' is not a priority. Type LOW, NORMAL or HIGH.");
            }
        }
    }

    private ElectricVehicle askVehicle(String prompt) throws InputCancelledException {
        System.out.println("Vehicles: " + vehicleIds());
        while (true) {
            String id = askNonEmpty(prompt);
            try {
                return manager.findVehicle(id);
            } catch (VehicleNotFoundException e) {
                System.out.println(e.getMessage() + ". Registered: " + vehicleIds());
            }
        }
    }

    private ChargingStation askStation(String prompt) throws InputCancelledException {
        System.out.println("Stations: " + stationIds());
        while (true) {
            String id = askNonEmpty(prompt);
            try {
                return manager.findStation(id);
            } catch (StationNotFoundException e) {
                System.out.println(e.getMessage() + ". Stations: " + stationIds());
            }
        }
    }

    private Reservation askReservation(String prompt) throws InputCancelledException {
        if (manager.getReservations().isEmpty()) {
            System.out.println("There are no reservations yet (use option 4).");
            throw new InputCancelledException();
        }
        System.out.println("Reservations: " + reservationIds());
        while (true) {
            String id = askNonEmpty(prompt);
            try {
                return manager.findReservation(id);
            } catch (ReservationNotFoundException e) {
                System.out.println(e.getMessage() + ". Reservations: " + reservationIds());
            }
        }
    }

    private String askNewVehicleId() throws InputCancelledException {
        while (true) {
            String id = askNonEmpty("Vehicle id (e.g. EV-500): ");
            try {
                manager.findVehicle(id);
                System.out.println("Vehicle " + id.toUpperCase() + " is already registered. Choose another id.");
            } catch (VehicleNotFoundException e) {
                return id;   // not found = the id is free
            }
        }
    }

    private String askNewStationId() throws InputCancelledException {
        while (true) {
            String id = askNonEmpty("Station id (e.g. S3): ");
            try {
                manager.findStation(id);
                System.out.println("Station " + id.toUpperCase() + " already exists. Choose another id.");
            } catch (StationNotFoundException e) {
                return id;
            }
        }
    }

    /** Main menu choice: keeps asking until a number from 0 to 13 is typed. */
    private int readMenuChoice() {
        while (true) {
            System.out.print("Your choice: ");
            if (!scanner.hasNextLine()) {      // input ended: leave cleanly instead of crashing
                System.out.println("\nInput ended.");
                return 0;
            }
            String answer = scanner.nextLine().trim();
            try {
                int choice = Integer.parseInt(answer);
                if (choice >= 0 && choice <= 13) {
                    return choice;
                }
            } catch (NumberFormatException e) {
                // handled below, same message as an out-of-range number
            }
            System.out.println("Please choose a number from 0 to 13.");
        }
    }

    // ------------------------------------------------------------ small helpers

    /** Returns the reservation, or null if the id does not exist. */
    private Reservation findReservationQuietly(String id) {
        try {
            return manager.findReservation(id);
        } catch (ReservationNotFoundException e) {
            return null;
        }
    }

    private Reservation findOpenReservation(ElectricVehicle vehicle) {
        for (Reservation r : manager.getReservations()) {
            if (r.getVehicle().equals(vehicle) && r.isCancellable()) {
                return r;
            }
        }
        return null;
    }

    private String vehicleIds() {
        String ids = "";
        for (ElectricVehicle v : manager.getVehicles()) {
            ids += (ids.isEmpty() ? "" : ", ") + v.getVehicleId()
                    + " (" + String.format("%.0f", v.getChargeLevel()) + "%)";
        }
        return ids.isEmpty() ? "none" : ids;
    }

    private String stationIds() {
        String ids = "";
        for (ChargingStation s : manager.getStations()) {
            ids += (ids.isEmpty() ? "" : ", ") + s.getStationId() + " " + s.getName()
                    + " (" + s.getAvailablePorts().size() + "/" + s.getPortCount() + " free)";
        }
        return ids.isEmpty() ? "none" : ids;
    }

    private String reservationIds() {
        String ids = "";
        for (Reservation r : manager.getReservations()) {
            ids += (ids.isEmpty() ? "" : ", ") + r.getReservationId() + " " + r.getVehicle().getVehicleId()
                    + " (" + r.getStatus() + ")";
        }
        return ids.isEmpty() ? "none" : ids;
    }

    private String openReservationIds() {
        String ids = "";
        for (Reservation r : manager.getReservations()) {
            if (r.isCancellable()) {
                ids += (ids.isEmpty() ? "" : ", ") + r.getReservationId() + " "
                        + r.getVehicle().getVehicleId() + " (" + r.getStatus() + ")";
            }
        }
        return ids.isEmpty() ? "none" : ids;
    }

    private static String format(double value) {
        return (value == Math.floor(value)) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
