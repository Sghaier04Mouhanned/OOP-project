package evcharging;

import evcharging.exception.ChargingException;
import evcharging.exception.InvalidReservationException;
import evcharging.exception.ReservationNotFoundException;
import evcharging.model.ChargingPort;
import evcharging.model.ChargingStation;
import evcharging.model.ElectricVehicle;
import evcharging.model.PortStatus;
import evcharging.model.Priority;
import evcharging.model.Reservation;
import evcharging.model.ReservationStatus;
import evcharging.model.SessionStatus;
import evcharging.service.ChargingCalculator;
import evcharging.service.ChargingManager;
import evcharging.service.ReportGenerator;
import evcharging.strategy.FirstComeFirstServedStrategy;
import evcharging.strategy.PriorityBasedStrategy;
import java.util.ArrayList;
import java.util.List;

/**
 * Tests for availability, allocation policies and battery-level updates.
 * Plain Java (no JUnit needed): run main(), every check prints PASS or FAIL.
 */
public class ChargingSystemTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("=== Port & station availability ===");
        testNewPortIsAvailable();
        testOccupyAndRelease();
        testOutOfService();
        testDuplicatePortRejected();

        System.out.println("\n=== Battery level updates ===");
        testChargeLevelPercentage();
        testChargeNeverExceedsCapacity();
        testNegativeEnergyRejected();
        testCalculatorUsesSlowerSide();
        testSimulationUpdatesBattery();

        System.out.println("\n=== Allocation policies ===");
        testFcfsPicksEarliest();
        testPriorityPicksHighest();
        testPriorityTieUsesArrivalOrder();
        testContentionOneWaits();
        testWaitingVehicleGetsPortAfterCompletion();

        System.out.println("\n=== Reservations ===");
        testCancelWaiting();
        testCancelActiveFreesPortForNext();
        testCannotCancelTwice();
        testUnknownReservation();
        testTargetBelowCurrentRejected();
        testPortFailureInterruptsSession();

        System.out.println("\n=== Port supply changes (repair, new port, failure) ===");
        testRepairServesWaitingVehicleImmediately();
        testNewPortServesWaitingVehicleImmediately();
        testRepairedBusyPortIsNotDoubleBooked();
        testFailedVehicleKeepsItsPlace();
        testFailureMovesVehicleToFreePort();

        System.out.println("\n=== Reporting ===");
        testUtilizationReport();
        testAverageWaitingTime();

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // ------------------------------------------------------------ helpers

    private static void check(boolean condition, String name) {
        if (condition) {
            passed++;
            System.out.println("  PASS  " + name);
        } else {
            failed++;
            System.out.println("  FAIL  " + name);
        }
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.001;
    }

    private static ChargingManager quietManager() {
        ChargingManager m = new ChargingManager();
        m.setVerbose(false);
        return m;
    }

    // Manager with one station S1 that has one 22 kW port, and two vehicles
    private static ChargingManager oneStationTwoVehicles() throws ChargingException {
        ChargingManager m = quietManager();
        ChargingStation s = new ChargingStation("S1", "Test Station");
        s.addPort("P1", 22);
        m.addStation(s);
        m.registerVehicles(new ElectricVehicle("A", "Car A", 50, 10, 22),
                           new ElectricVehicle("B", "Car B", 50, 10, 22));
        return m;
    }

    // ------------------------------------------------------------ availability

    static void testNewPortIsAvailable() {
        ChargingStation s = new ChargingStation("S1", "Test");
        ChargingPort p = s.addPort("P1", 22);
        check(p.isAvailable() && s.getAvailablePorts().size() == 1, "a new port is available");
    }

    static void testOccupyAndRelease() {
        ChargingStation s = new ChargingStation("S1", "Test");
        ChargingPort p = s.addPort("P1", 22);
        p.occupy();
        boolean busy = !p.isAvailable() && s.getAvailablePorts().isEmpty();
        p.release();
        check(busy && p.isAvailable(), "occupy() makes a port unavailable, release() frees it");
    }

    static void testOutOfService() {
        ChargingStation s = new ChargingStation("S1", "Test");
        s.addPorts(22, 50);
        s.findPort("P2").setOutOfService(true);
        boolean oneLeft = s.getAvailablePorts().size() == 1;
        s.findPort("P2").release();   // must not bring a broken port back
        boolean stillBroken = s.findPort("P2").getStatus() == PortStatus.OUT_OF_SERVICE;
        s.findPort("P2").setOutOfService(false);
        check(oneLeft && stillBroken && s.getAvailablePorts().size() == 2,
                "out-of-service port is not available until repaired");
    }

    static void testDuplicatePortRejected() {
        ChargingStation s = new ChargingStation("S1", "Test");
        s.addPort("P1", 22);
        try {
            s.addPort("p1", 50);
            check(false, "duplicate port id is rejected");
        } catch (IllegalArgumentException e) {
            check(true, "duplicate port id is rejected");
        }
    }

    // ------------------------------------------------------------ battery

    static void testChargeLevelPercentage() {
        ElectricVehicle v = new ElectricVehicle("V", "Test", 60, 15, 50);
        check(near(v.getChargeLevel(), 25.0), "15 kWh of 60 kWh = 25 %");
    }

    static void testChargeNeverExceedsCapacity() {
        ElectricVehicle v = new ElectricVehicle("V", "Test", 40, 35, 50);
        v.charge(20);
        check(near(v.getCurrentChargeKwh(), 40) && v.isFullyCharged(), "charge is capped at capacity");
    }

    static void testNegativeEnergyRejected() {
        ElectricVehicle v = new ElectricVehicle("V", "Test", 40, 10, 50);
        try {
            v.charge(-5);
            check(false, "negative energy throws IllegalArgumentException");
        } catch (IllegalArgumentException e) {
            check(near(v.getCurrentChargeKwh(), 10), "negative energy throws IllegalArgumentException");
        }
    }

    static void testCalculatorUsesSlowerSide() {
        ChargingCalculator calc = new ChargingCalculator();
        ChargingStation s = new ChargingStation("S", "Test");
        ChargingPort fast = s.addPort("P1", 150);
        ElectricVehicle v = new ElectricVehicle("V", "Test", 60, 0, 11);
        double energy60 = calc.calculateEnergy(v, fast, 100, 60);
        check(near(calc.getChargingPower(v, fast), 11) && near(energy60, 11 * ChargingCalculator.EFFICIENCY),
                "power = min(vehicle, port); energy = power x time x efficiency");
    }

    static void testSimulationUpdatesBattery() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation r = m.createReservation("A", "S1", 80);
        double before = r.getVehicle().getChargeLevel();
        m.advanceTime(30);
        double after = r.getVehicle().getChargeLevel();
        double expectedKwh = 22 * 0.5 * ChargingCalculator.EFFICIENCY;
        check(after > before && near(r.getSession().getEnergyDeliveredKwh(), expectedKwh),
                "30 min on 22 kW adds " + String.format("%.2f", expectedKwh) + " kWh");
        m.advanceTime(300);
        check(r.getStatus() == ReservationStatus.COMPLETED && near(r.getVehicle().getChargeLevel(), 80),
                "charging stops exactly at the target level");
    }

    // ------------------------------------------------------------ allocation

    static void testFcfsPicksEarliest() {
        ChargingStation s = new ChargingStation("S", "Test");
        ElectricVehicle v1 = new ElectricVehicle("V1", "Test", 50, 10, 22);
        ElectricVehicle v2 = new ElectricVehicle("V2", "Test", 50, 10, 22);
        Reservation late = new Reservation(v1, s, 10, 80, Priority.HIGH);
        Reservation early = new Reservation(v2, s, 5, 80, Priority.LOW);
        List<Reservation> waiting = new ArrayList<Reservation>();
        waiting.add(late);
        waiting.add(early);
        check(new FirstComeFirstServedStrategy().selectNext(waiting) == early,
                "FCFS picks the earliest request, whatever its priority");
    }

    static void testPriorityPicksHighest() {
        ChargingStation s = new ChargingStation("S", "Test");
        ElectricVehicle v1 = new ElectricVehicle("V1", "Test", 50, 10, 22);
        ElectricVehicle v2 = new ElectricVehicle("V2", "Test", 50, 10, 22);
        Reservation early = new Reservation(v1, s, 0, 80, Priority.LOW);
        Reservation urgent = new Reservation(v2, s, 30, 80, Priority.HIGH);
        List<Reservation> waiting = new ArrayList<Reservation>();
        waiting.add(early);
        waiting.add(urgent);
        check(new PriorityBasedStrategy().selectNext(waiting) == urgent,
                "Priority-based picks HIGH before an earlier LOW");
    }

    static void testPriorityTieUsesArrivalOrder() {
        ChargingStation s = new ChargingStation("S", "Test");
        ElectricVehicle v1 = new ElectricVehicle("V1", "Test", 50, 10, 22);
        ElectricVehicle v2 = new ElectricVehicle("V2", "Test", 50, 10, 22);
        Reservation second = new Reservation(v1, s, 8, 80, Priority.NORMAL);
        Reservation first = new Reservation(v2, s, 3, 80, Priority.NORMAL);
        List<Reservation> waiting = new ArrayList<Reservation>();
        waiting.add(second);
        waiting.add(first);
        check(new PriorityBasedStrategy().selectNext(waiting) == first
                && new PriorityBasedStrategy().selectNext(new ArrayList<Reservation>()) == null,
                "equal priorities fall back to arrival order; empty list gives null");
    }

    static void testContentionOneWaits() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 80);
        Reservation b = m.createReservation("B", "S1", 80);
        check(a.isActive() && b.isWaiting() && m.getWaitingReservations("S1").size() == 1,
                "2 vehicles, 1 port: first charges, second waits");
    }

    static void testWaitingVehicleGetsPortAfterCompletion() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 30);
        Reservation b = m.createReservation("B", "S1", 30);
        m.advanceTime(120);
        check(a.getStatus() == ReservationStatus.COMPLETED && b.getSession() != null
                && b.getSession().getStartTime() == a.getSession().getEndTime(),
                "waiting vehicle starts the minute the port is released");
    }

    // ------------------------------------------------------------ reservations

    static void testCancelWaiting() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        m.createReservation("A", "S1", 80);
        Reservation b = m.createReservation("B", "S1", 80);
        m.cancelReservation(b.getReservationId());
        check(b.getStatus() == ReservationStatus.CANCELLED && m.getWaitingReservations("S1").isEmpty()
                && b.getSession() == null, "cancelling a waiting reservation removes it from the queue");
    }

    static void testCancelActiveFreesPortForNext() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 80);
        Reservation b = m.createReservation("B", "S1", 80);
        m.advanceTime(10);
        m.cancelReservation(a.getReservationId());
        check(a.getSession().getStatus() == SessionStatus.INTERRUPTED && b.isActive(),
                "cancelling an active reservation interrupts it and gives the port to the next one");
    }

    static void testCannotCancelTwice() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 80);
        m.cancelReservation(a.getReservationId());
        try {
            m.cancelReservation(a.getReservationId());
            check(false, "cancelling twice throws InvalidReservationException");
        } catch (InvalidReservationException e) {
            check(true, "cancelling twice throws InvalidReservationException");
        }
    }

    static void testUnknownReservation() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        try {
            m.findReservation("R-NOPE");
            check(false, "unknown id throws ReservationNotFoundException");
        } catch (ReservationNotFoundException e) {
            check(true, "unknown id throws ReservationNotFoundException");
        }
    }

    static void testTargetBelowCurrentRejected() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();   // vehicles are at 20 %
        try {
            m.createReservation("A", "S1", 15);
            check(false, "target below current level is rejected");
        } catch (InvalidReservationException e) {
            check(true, "target below current level is rejected");
        }
    }

    static void testPortFailureInterruptsSession() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 80);
        m.advanceTime(5);
        m.findStation("S1").findPort("P1").setOutOfService(true);   // broken directly on the station
        m.advanceTime(1);
        check(a.getStatus() == ReservationStatus.WAITING
                && a.getSession().getStatus() == SessionStatus.INTERRUPTED,
                "a port failure interrupts the session and puts the reservation back in the queue");
    }

    // ------------------------------------------------------------ port supply changes

    // A: the only port is broken, a vehicle waits, the port is repaired
    static void testRepairServesWaitingVehicleImmediately() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        m.setPortOutOfService("S1", "P1", true);
        Reservation a = m.createReservation("A", "S1", 80);
        boolean waitedWhileBroken = a.isWaiting();
        m.setPortOutOfService("S1", "P1", false);   // no advanceTime() needed
        check(waitedWhileBroken && a.isActive() && a.getSession().getPort().getPortId().equals("P1"),
                "A: a repaired port is given to the waiting vehicle immediately");
    }

    // B: a vehicle waits, the operator adds a second port
    static void testNewPortServesWaitingVehicleImmediately() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        m.createReservation("A", "S1", 80);
        Reservation b = m.createReservation("B", "S1", 80);
        m.addPort("S1", "P2", 22);
        check(b.isActive() && b.getSession().getPort().getPortId().equals("P2"),
                "B: a newly added port is given to the waiting vehicle immediately");
    }

    // C: a busy port is broken and repaired before time moves: no second vehicle on it
    static void testRepairedBusyPortIsNotDoubleBooked() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 80);
        Reservation b = m.createReservation("B", "S1", 80);
        ChargingPort p1 = m.findStation("S1").findPort("P1");
        p1.setOutOfService(true);     // directly on the port, bypassing the manager
        p1.setOutOfService(false);
        boolean stillOccupied = p1.getStatus() == PortStatus.OCCUPIED;
        m.advanceTime(10);
        check(stillOccupied && a.isActive() && b.isWaiting() && a.getSessions().size() == 1
                && p1.getOccupiedMinutes() == 10,
                "C: a repaired port that is still in use is not given to a second vehicle");
    }

    // C (through the manager): the interrupted vehicle keeps its place in the queue
    static void testFailedVehicleKeepsItsPlace() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        Reservation a = m.createReservation("A", "S1", 80);
        Reservation b = m.createReservation("B", "S1", 80);
        m.advanceTime(5);
        m.setPortOutOfService("S1", "P1", true);
        boolean bothWaiting = a.isWaiting() && b.isWaiting();
        m.setPortOutOfService("S1", "P1", false);
        check(bothWaiting && a.isActive() && b.isWaiting() && a.getSessions().size() == 2,
                "C: after a failure the vehicle keeps its place and resumes first");
    }

    // D + F: a port fails while another port is free
    static void testFailureMovesVehicleToFreePort() throws ChargingException {
        ChargingManager m = quietManager();
        ChargingStation s = new ChargingStation("S1", "Test");
        s.addPorts(22, 22);
        m.addStation(s);
        m.registerVehicle(new ElectricVehicle("A", "Car A", 50, 10, 22));
        Reservation a = m.createReservation("A", "S1", 80);
        m.advanceTime(10);
        m.setPortOutOfService("S1", "P1", true);   // checked at once, not at the next tick
        boolean movedAtOnce = a.isActive() && a.getSession().getPort().getPortId().equals("P2")
                && a.getSessions().get(0).getStatus() == SessionStatus.INTERRUPTED;
        double before = a.getVehicle().getChargeLevel();
        m.advanceTime(60);
        check(movedAtOnce && a.getVehicle().getChargeLevel() > before,
                "D/F: a failing port moves the vehicle to a free port at once and it keeps charging");
    }

    static void testUtilizationReport() throws ChargingException {
        ChargingManager m = quietManager();
        ChargingStation s = new ChargingStation("S1", "Test");
        s.addPorts(22, 22);
        m.addStation(s);
        m.registerVehicle(new ElectricVehicle("A", "Car A", 100, 0, 22));
        m.createReservation("A", "S1", 100);
        m.advanceTime(60);   // one of two ports busy for the whole hour
        ReportGenerator rg = new ReportGenerator();
        double[][] table = rg.buildPortUtilizationTable(m);
        check(near(rg.getStationUtilization(s, 60), 50.0) && near(table[0][0], 100.0)
                && near(table[0][1], 0.0), "utilization: 1 of 2 ports busy = 50 %");
    }

    static void testAverageWaitingTime() throws ChargingException {
        ChargingManager m = oneStationTwoVehicles();
        ReportGenerator rg = new ReportGenerator();
        check(near(rg.getAverageWaitingTime(m.getReservations()), 0.0),
                "average wait is 0 when nothing was served");
        Reservation a = m.createReservation("A", "S1", 30);   // starts at once: waits 0
        Reservation b = m.createReservation("B", "S1", 30);   // waits until A finishes
        m.advanceTime(120);
        double expected = (0 + a.getSession().getEndTime()) / 2.0;
        check(near(rg.getAverageWaitingTime(m.getReservations()), expected) && b.getSession() != null,
                "average wait = (0 + " + a.getSession().getEndTime() + ") / 2 = " + expected + " min");
    }
}
