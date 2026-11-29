package evcharging.service;

import evcharging.model.ChargingPort;
import evcharging.model.ChargingSession;
import evcharging.model.ChargingStation;
import evcharging.model.Reservation;
import evcharging.model.ReservationStatus;
import evcharging.model.SessionStatus;
import java.io.FileNotFoundException;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Builds the utilization and session report.
 *
 * Course concepts: 2D (jagged) array, file output with PrintWriter,
 * "throws FileNotFoundException", try/finally to always close the file.
 */
public class ReportGenerator {

    /** Share of the available port time that was used, in %. */
    public double getStationUtilization(ChargingStation station, int elapsed) {
        if (elapsed <= 0 || station.getPortCount() == 0) {
            return 0.0;
        }
        return station.getTotalOccupiedMinutes() * 100.0 / (station.getPortCount() * elapsed);
    }

    public List<ChargingSession> getCompletedSessions(List<Reservation> reservations) {
        List<ChargingSession> completed = new ArrayList<ChargingSession>();
        for (Reservation r : reservations) {
            ChargingSession s = r.getSession();
            if (s != null && s.getStatus() == SessionStatus.COMPLETED) {
                completed.add(s);
            }
        }
        return completed;
    }

    /**
     * Average minutes vehicles waited between their request and the start of
     * charging. Only reservations that got a port are counted. This is the
     * main figure for comparing allocation strategies.
     */
    public double getAverageWaitingTime(List<Reservation> reservations) {
        int totalWait = 0;
        int served = 0;
        for (Reservation r : reservations) {
            if (r.getSession() != null) {
                totalWait += r.getWaitingTime(0);   // time until the first session started
                served++;
            }
        }
        return (served == 0) ? 0.0 : (double) totalWait / served;
    }

    /**
     * Utilization (%) of every port: row = station, column = port.
     * Stations can have a different number of ports, so the array is jagged.
     */
    public double[][] buildPortUtilizationTable(ChargingManager manager) {
        List<ChargingStation> stations = manager.getStations();
        int elapsed = manager.getCurrentTime();
        double[][] table = new double[stations.size()][];
        for (int i = 0; i < stations.size(); i++) {
            List<ChargingPort> ports = stations.get(i).getPorts();
            table[i] = new double[ports.size()];
            for (int j = 0; j < ports.size(); j++) {
                table[i][j] = (elapsed == 0) ? 0.0 : ports.get(j).getOccupiedMinutes() * 100.0 / elapsed;
            }
        }
        return table;
    }

    public String generateReport(ChargingManager manager) {
        int elapsed = manager.getCurrentTime();
        List<ChargingStation> stations = manager.getStations();
        List<Reservation> reservations = manager.getReservations();
        double[][] portTable = buildPortUtilizationTable(manager);
        StringBuilder sb = new StringBuilder();

        sb.append("================ EV CHARGING REPORT ================\n");
        sb.append("Simulated time : ").append(elapsed).append(" min\n");
        sb.append("Strategy       : ").append(manager.getStrategy().getName()).append("\n\n");

        sb.append("--- Station utilization ---\n");
        for (int i = 0; i < stations.size(); i++) {
            ChargingStation st = stations.get(i);
            sb.append(String.format("%-4s %-22s %d port(s)  utilization %5.1f%%%n", st.getStationId(),
                    st.getName(), st.getPortCount(), getStationUtilization(st, elapsed)));
            List<ChargingPort> ports = st.getPorts();
            for (int j = 0; j < ports.size(); j++) {
                ChargingPort p = ports.get(j);
                sb.append(String.format("       %-4s %5.0f kW  %-14s used %4d min (%5.1f%%)%n",
                        p.getPortId(), p.getMaxPowerKw(), p.getStatus(), p.getOccupiedMinutes(),
                        portTable[i][j]));
            }
        }

        List<ChargingSession> completed = getCompletedSessions(reservations);
        double totalEnergy = 0;
        sb.append("\n--- Completed charging sessions (").append(completed.size()).append(") ---\n");
        for (ChargingSession s : completed) {
            sb.append("  ").append(s).append("\n");
            totalEnergy += s.getEnergyDeliveredKwh();
        }
        sb.append(String.format("  Total energy delivered: %.2f kWh%n", totalEnergy));

        // Counters per status, stored in an array indexed by the enum's ordinal()
        ReservationStatus[] statuses = ReservationStatus.values();
        int[] counts = new int[statuses.length];
        for (Reservation r : reservations) {
            counts[r.getStatus().ordinal()]++;
        }
        sb.append("\n--- Reservations (").append(reservations.size()).append(") ---\n");
        for (int i = 0; i < statuses.length; i++) {
            sb.append(String.format("  %-10s %d%n", statuses[i], counts[i]));
        }
        sb.append(String.format("  Average wait before charging: %.1f min%n",
                getAverageWaitingTime(reservations)));
        for (Reservation r : reservations) {
            sb.append("  ").append(r).append("\n");
        }
        sb.append("====================================================\n");
        return sb.toString();
    }

    /** Writes the report to a text file. */
    public void saveReport(ChargingManager manager, String fileName) throws FileNotFoundException {
        PrintWriter out = new PrintWriter(fileName);
        try {
            out.print(generateReport(manager));
        } finally {
            out.close();   // finally runs whether or not an error happened
        }
    }
}
