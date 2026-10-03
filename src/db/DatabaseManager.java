package db;

import model.User;
import model.Reservation;
import model.Bill;

import java.io.*;
import java.time.LocalDateTime;
import java.util.*;

/**
 * File-based persistence layer.
 * Saves/loads data to plain text files in the data/ directory.
 *
 * DS Used: File I/O with BufferedReader/PrintWriter, HashMap for users
 */
public class DatabaseManager {

    private static final String DATA_DIR = "data";
    private static final String USERS_FILE = DATA_DIR + "/users.txt";
    private static final String RESERVATIONS_FILE = DATA_DIR + "/reservations.txt";
    private static final String BILLS_FILE = DATA_DIR + "/bills.txt";

    public void ensureDataDir() {
        File dir = new File(DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    // ─────────────────────── USERS ───────────────────────

    public void saveUsers(Map<String, User> users) {
        ensureDataDir();
        try (PrintWriter out = new PrintWriter(new FileWriter(USERS_FILE))) {
            for (User u : users.values()) {
                // Format: username|passwordHash|role|plate
                out.println(u.getUsername() + "|" + u.getPasswordHash() + "|" +
                            u.getRole() + "|" + (u.getVehiclePlate() == null ? "" : u.getVehiclePlate()));
            }
            System.out.println("  [DB] Users saved (" + users.size() + " records).");
        } catch (IOException e) {
            System.out.println("  [!] Error saving users: " + e.getMessage());
        }
    }

    public Map<String, User> loadUsers() {
        Map<String, User> users = new HashMap<>();
        File file = new File(USERS_FILE);
        if (!file.exists()) return users;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split("\\|", -1);
                if (parts.length >= 3) {
                    String username = parts[0];
                    String passHash = parts[1];
                    User.Role role  = User.Role.valueOf(parts[2]);
                    String plate    = (parts.length > 3 && !parts[3].isEmpty()) ? parts[3] : null;
                    users.put(username, new User(username, passHash, role, plate));
                }
            }
            System.out.println("  [DB] Users loaded (" + users.size() + " records).");
        } catch (IOException e) {
            System.out.println("  [!] Error loading users: " + e.getMessage());
        }
        return users;
    }

    // ─────────────────────── BILLS ───────────────────────

    public void saveBills(List<Bill> bills) {
        ensureDataDir();
        try (PrintWriter out = new PrintWriter(new FileWriter(BILLS_FILE))) {
            for (Bill b : bills) {
                // Format: billId|plate|spaceId|lotId|lotName|vehicleType|checkIn|checkOut|ratePerHour|status|method|txnId
                out.println(b.getBillId() + "|" + b.getPlateNumber() + "|" +
                            b.getSpaceId() + "|" + b.getLotId() + "|" +
                            b.getLotName() + "|" + b.getVehicleType() + "|" +
                            b.getCheckIn() + "|" + b.getCheckOut() + "|" +
                            b.getRatePerHour() + "|" + b.getPaymentStatus() + "|" +
                            b.getPaymentMethod() + "|" + b.getTransactionId());
            }
            System.out.println("  [DB] Bills saved (" + bills.size() + " records).");
        } catch (IOException e) {
            System.out.println("  [!] Error saving bills: " + e.getMessage());
        }
    }

    public List<Bill> loadBills() {
        List<Bill> bills = new ArrayList<>();
        File file = new File(BILLS_FILE);
        if (!file.exists()) return bills;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 9) {
                    int billId           = Integer.parseInt(p[0]);
                    String plateNumber   = p[1];
                    int spaceId          = Integer.parseInt(p[2]);
                    int lotId            = Integer.parseInt(p[3]);
                    String lotName       = p[4];
                    String vehicleType   = p[5];
                    LocalDateTime checkIn  = LocalDateTime.parse(p[6]);
                    LocalDateTime checkOut = LocalDateTime.parse(p[7]);
                    double ratePerHour   = Double.parseDouble(p[8]);
                    String payStatus     = p.length >= 10 ? p[9] : "UNPAID";
                    String payMethod     = p.length >= 11 ? p[10] : "NONE";
                    String txnId         = p.length >= 12 ? p[11] : "NONE";

                    bills.add(new Bill(billId, plateNumber, spaceId, lotId,
                                      lotName, vehicleType, checkIn, checkOut, ratePerHour,
                                      payStatus, payMethod, txnId));
                }
            }
            System.out.println("  [DB] Bills loaded (" + bills.size() + " records).");
        } catch (Exception e) {
            System.out.println("  [!] Error loading bills: " + e.getMessage());
        }
        return bills;
    }

    // ─────────────────────── RESERVATIONS ───────────────────────

    public void saveReservations(List<Reservation> reservations) {
        ensureDataDir();
        try (PrintWriter out = new PrintWriter(new FileWriter(RESERVATIONS_FILE))) {
            for (Reservation r : reservations) {
                // Format: id|plate|spaceId|lotId|start|end
                out.println(r.getId() + "|" + r.getPlateNumber() + "|" +
                            r.getSpaceId() + "|" + r.getLotId() + "|" +
                            r.getStart() + "|" + r.getEnd());
            }
            System.out.println("  [DB] Reservations saved (" + reservations.size() + " records).");
        } catch (IOException e) {
            System.out.println("  [!] Error saving reservations: " + e.getMessage());
        }
    }

    public List<Reservation> loadReservations() {
        List<Reservation> reservations = new ArrayList<>();
        File file = new File(RESERVATIONS_FILE);
        if (!file.exists()) return reservations;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\\|", -1);
                if (p.length >= 6) {
                    int id               = Integer.parseInt(p[0]);
                    String plateNumber   = p[1];
                    int spaceId          = Integer.parseInt(p[2]);
                    int lotId            = Integer.parseInt(p[3]);
                    LocalDateTime start  = LocalDateTime.parse(p[4]);
                    LocalDateTime end    = LocalDateTime.parse(p[5]);

                    reservations.add(new Reservation(id, plateNumber, spaceId, lotId, start, end));
                }
            }
            System.out.println("  [DB] Reservations loaded (" + reservations.size() + " records).");
        } catch (Exception e) {
            System.out.println("  [!] Error loading reservations: " + e.getMessage());
        }
        return reservations;
    }
}
