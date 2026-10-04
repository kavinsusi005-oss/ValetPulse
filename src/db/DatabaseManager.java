package db;

import model.User;
import model.Reservation;
import model.Bill;
import model.ParkingLot;
import model.ParkingSpace;
import model.ParkingSession;
import model.ParkingSite;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;

/**
 * File-based persistence layer.
 * Saves/loads data to plain text files in the data/ directory.
 *
 * DS Used: File I/O with BufferedReader/PrintWriter, HashMap for users
 */
public class DatabaseManager {

    // The packaged Driver and Captain apps run from different folders. A
    // per-user location ensures both processes always read the same records.
    private static final String DATA_DIR = Path.of(System.getProperty("user.home"),
            ".valetpulse", "data").toString();
    private static final String USERS_FILE = DATA_DIR + "/users.txt";
    private static final String RESERVATIONS_FILE = DATA_DIR + "/reservations.txt";
    private static final String BILLS_FILE = DATA_DIR + "/bills.txt";
    private static final String PARKING_SESSIONS_FILE = DATA_DIR + "/parking_sessions.txt";
    private static final String PARKING_SITE_FILE = DATA_DIR + "/parking_site.txt";

    public void ensureDataDir() {
        File dir = new File(DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        migrateLegacyProjectData();
    }

    /** Imports existing project-local records once, without overwriting shared data. */
    private void migrateLegacyProjectData() {
        Path legacyDir = Path.of("data").toAbsolutePath().normalize();
        Path sharedDir = Path.of(DATA_DIR).toAbsolutePath().normalize();
        if (legacyDir.equals(sharedDir)) return;

        String[] fileNames = {"users.txt", "reservations.txt", "bills.txt", "parking_sessions.txt", "parking_site.txt"};
        for (String fileName : fileNames) {
            Path source = legacyDir.resolve(fileName);
            Path target = sharedDir.resolve(fileName);
            try {
                if (Files.isRegularFile(source) && !Files.exists(target)) {
                    Files.copy(source, target);
                }
            } catch (IOException e) {
                System.out.println("  [!] Error migrating " + fileName + ": " + e.getMessage());
            }
        }
    }

    // ─────────────────────── USERS ───────────────────────

    public void saveUsers(Map<String, User> users) {
        ensureDataDir();
        try (PrintWriter out = new PrintWriter(new FileWriter(USERS_FILE))) {
            for (User u : users.values()) {
                // Format: username|passwordHash|role|plate|phone
                out.println(u.getUsername() + "|" + u.getPasswordHash() + "|" +
                            u.getRole() + "|" + (u.getVehiclePlate() == null ? "" : u.getVehiclePlate()) + "|" +
                            (u.getPhoneNumber() == null ? "" : u.getPhoneNumber()));
            }
            System.out.println("  [DB] Users saved (" + users.size() + " records).");
        } catch (IOException e) {
            System.out.println("  [!] Error saving users: " + e.getMessage());
        }
    }

    public Map<String, User> loadUsers() {
        ensureDataDir();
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
                    String phone    = (parts.length > 4 && !parts[4].isEmpty()) ? parts[4] : null;
                    users.put(username, new User(username, passHash, role, plate, phone));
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
        ensureDataDir();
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
        ensureDataDir();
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

    // ─────────────────────── PARKING SITE PROFILE ───────────────────────

    /** Saves the mall/complex profile configured by the Captain on first launch. */
    public void saveParkingSite(ParkingSite site) {
        ensureDataDir();
        try (PrintWriter out = new PrintWriter(new FileWriter(PARKING_SITE_FILE))) {
            // Format: name|location|adminName|adminPhone|carSlots|bikeSlots
            out.println(site.getName() + "|" + site.getLocation() + "|" +
                    site.getAdminName() + "|" + site.getAdminPhone() + "|" +
                    site.getCarSlots() + "|" + site.getBikeSlots());
        } catch (IOException e) {
            System.out.println("  [!] Error saving parking site: " + e.getMessage());
        }
    }

    /** Returns null until a Captain has completed the first-launch setup. */
    public ParkingSite loadParkingSite() {
        ensureDataDir();
        File file = new File(PARKING_SITE_FILE);
        if (!file.exists()) return null;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line = br.readLine();
            if (line == null) return null;
            String[] p = line.split("\\|", -1);
            if (p.length != 6) return null;
            return new ParkingSite(p[0], p[1], p[2], p[3],
                    Integer.parseInt(p[4]), Integer.parseInt(p[5]));
        } catch (IOException | IllegalArgumentException e) {
            System.out.println("  [!] Error loading parking site: " + e.getMessage());
            return null;
        }
    }

    // ─────────────────────── LIVE PARKING SESSIONS ───────────────────────

    /**
     * Persists the mutable state of every parking space.  This is the shared
     * hand-off between the Driver and Captain desktop applications.
     */
    public synchronized void saveParkingSessions(List<ParkingLot> lots) {
        ensureDataDir();
        Path target = Path.of(PARKING_SESSIONS_FILE);
        Path temporary;
        try {
            temporary = Files.createTempFile(Path.of(DATA_DIR), "parking-sessions-", ".tmp");
        } catch (IOException e) {
            System.out.println("  [!] Error preparing parking session save: " + e.getMessage());
            return;
        }

        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(
                temporary, StandardCharsets.UTF_8))) {
            for (ParkingLot lot : lots) {
                for (ParkingSpace space : lot.getSpaces()) {
                    String plate = space.getOccupiedByPlate() == null ? "" : space.getOccupiedByPlate();
                    String since = space.getOccupiedSince() == null ? "" : space.getOccupiedSince().toString();
                    // Format: spaceId|status|plate|occupiedSince
                    out.println(space.getId() + "|" + space.getStatus() + "|" + plate + "|" + since);
                }
            }
        } catch (IOException e) {
            System.out.println("  [!] Error saving parking sessions: " + e.getMessage());
            return;
        }

        try {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveError) {
                System.out.println("  [!] Error publishing parking sessions: " + moveError.getMessage());
            }
        } catch (IOException e) {
            System.out.println("  [!] Error publishing parking sessions: " + e.getMessage());
        }
    }

    /** Loads the latest shared snapshot. Missing or malformed rows are ignored. */
    public Map<Integer, ParkingSession> loadParkingSessions() {
        ensureDataDir();
        Map<Integer, ParkingSession> sessions = new HashMap<>();
        File file = new File(PARKING_SESSIONS_FILE);
        if (!file.exists()) return sessions;

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split("\\|", -1);
                if (p.length < 4) continue;
                try {
                    int spaceId = Integer.parseInt(p[0]);
                    ParkingSpace.Status status = ParkingSpace.Status.valueOf(p[1]);
                    String plate = p[2].isBlank() ? null : p[2];
                    LocalDateTime since = p[3].isBlank() ? null : LocalDateTime.parse(p[3]);
                    sessions.put(spaceId, new ParkingSession(spaceId, status, plate, since));
                } catch (IllegalArgumentException ignored) {
                    // Keep a single corrupt record from hiding valid active drivers.
                }
            }
        } catch (IOException e) {
            System.out.println("  [!] Error loading parking sessions: " + e.getMessage());
        }
        return sessions;
    }
}
