package ui;

import model.User;
import model.User.Role;
import model.Vehicle;
import model.Vehicle.VehicleType;
import model.ParkingSpace;
import model.ParkingLot;
import model.Reservation;
import model.Bill;

import service.AuthService;
import service.ParkingService;
import service.ReservationService;
import service.BillingService;
import service.SecurityService;
import service.SecurityService.OverstayIncident;

import algorithms.Graph;
import algorithms.Dijkstra;
import db.DatabaseManager;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Random;
import java.util.Scanner;

/**
 * Two-Sided Console UI:
 *   Side 1: User / Driver Portal (Booking, Navigation, Billing, 2-Step Safe Verification)
 *   Side 2: Admin / Security Control Center (Monitoring, Customer Contact, Overstay Detection, Police Dispatch)
 */
public class ConsoleUI {

    private final AuthService        auth;
    private final ParkingService     parking;
    private final ReservationService reservation;
    private final BillingService     billing;
    private final SecurityService    security;
    private final DatabaseManager    db;
    private final Scanner            sc;
    private Graph                    lotLayoutGraph;

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private User currentUser = null;

    public ConsoleUI() {
        this.auth        = new AuthService();
        this.parking     = new ParkingService();
        this.reservation = new ReservationService();
        this.billing     = new BillingService();
        this.security    = new SecurityService();
        this.db          = new DatabaseManager();
        this.sc          = new Scanner(System.in);

        buildLotGraph();
        seedDemoData();
        loadFromDatabase();
    }

    private void buildLotGraph() {
        lotLayoutGraph = new Graph();
        lotLayoutGraph.addNode(0, "Main Entrance");
        lotLayoutGraph.addNode(100, "Junction A (Block 1)");
        lotLayoutGraph.addNode(200, "Junction B (Block 2)");

        lotLayoutGraph.addEdge(0, 100, 5.0);
        lotLayoutGraph.addEdge(0, 200, 7.0);

        lotLayoutGraph.addNode(1, "Space #1 (CAR)");
        lotLayoutGraph.addNode(2, "Space #2 (CAR)");
        lotLayoutGraph.addNode(3, "Space #3 (BIKE)");
        lotLayoutGraph.addNode(4, "Space #4 (BIKE)");

        lotLayoutGraph.addEdge(100, 1, 5.0);
        lotLayoutGraph.addEdge(100, 2, 15.0);
        lotLayoutGraph.addEdge(100, 3, 2.0);
        lotLayoutGraph.addEdge(100, 4, 10.0);

        lotLayoutGraph.addNode(6, "Space #6 (CAR)");
        lotLayoutGraph.addNode(7, "Space #7 (BIKE)");

        lotLayoutGraph.addEdge(200, 6, 5.0);
        lotLayoutGraph.addEdge(200, 7, 1.0);
        lotLayoutGraph.addEdge(100, 200, 8.0);
    }

    private void seedDemoData() {
        System.out.println("\n  [System] Initializing Two-Sided Smart Parking & Security System...");
        parking.addLot("Lot A", "Block 1 - Main Gate");
        parking.addLot("Lot B", "Block 2 - Side Gate");

        parking.addSpace(1, "CAR",  10.0);
        parking.addSpace(1, "CAR",  20.0);
        parking.addSpace(1, "BIKE", 5.0);
        parking.addSpace(1, "BIKE", 15.0);

        parking.addSpace(2, "CAR",  12.0);
        parking.addSpace(2, "BIKE",  8.0);
        System.out.println("  [System] System ready.\n");
    }

    private void loadFromDatabase() {
        var loadedUsers = db.loadUsers();
        if (!loadedUsers.isEmpty()) {
            auth.setUserStore(loadedUsers);
        }
        var loadedBills = db.loadBills();
        for (Bill b : loadedBills) {
            billing.addBill(b);
        }
        var loadedRes = db.loadReservations();
        if (!loadedRes.isEmpty()) {
            reservation.setReservations(loadedRes);
        }
    }

    private void saveToDatabase() {
        db.saveUsers(auth.getUserStore());
        db.saveReservations(reservation.getReservations());
        System.out.println("  [✓] All data saved to disk.");
    }

    public void start() {
        printBanner();
        boolean running = true;
        while (running) {
            if (currentUser == null) {
                running = showAuthMenu();
            } else if (currentUser.isAdmin()) {
                running = showAdminMenu();
            } else {
                running = showDriverMenu();
            }
        }
        saveToDatabase();
        System.out.println("\n  Goodbye! Thank you for using Smart Parking System.");
        sc.close();
    }

    // ─────────────────────────────────────────────
    //  AUTHENTICATION MENU
    // ─────────────────────────────────────────────
    private boolean showAuthMenu() {
        System.out.println("\n+----------------------------------------------------+");
        System.out.println("|      SMART PARKING & SECURITY SYSTEM PORTAL        |");
        System.out.println("+----------------------------------------------------+");
        System.out.println("|  1. Login                                          |");
        System.out.println("|  2. Register New Driver (User Side)                |");
        System.out.println("|  3. Save System State to Disk                      |");
        System.out.println("|  0. Exit                                           |");
        System.out.println("+----------------------------------------------------+");
        System.out.print("  Choice: ");
        String choice = sc.nextLine().trim();

        switch (choice) {
            case "1": doLogin(); break;
            case "2": doRegister(); break;
            case "3": saveToDatabase(); break;
            case "0": return false;
            default:  System.out.println("  [!] Invalid option.");
        }
        return true;
    }

    private void doLogin() {
        System.out.print("  Username: ");
        String user = sc.nextLine().trim();
        System.out.print("  Password: ");
        String pass = sc.nextLine().trim();
        currentUser = auth.login(user, pass);
    }

    private void doRegister() {
        System.out.print("  New Username: ");
        String user = sc.nextLine().trim();
        System.out.print("  Password: ");
        String pass = sc.nextLine().trim();
        System.out.print("  Vehicle Plate (e.g. TN01AB1234): ");
        String plate = sc.nextLine().trim().toUpperCase();
        System.out.print("  Emergency Phone Number (e.g. +91-9876543210): ");
        String phone = sc.nextLine().trim();

        if (auth.register(user, pass, Role.DRIVER, plate)) {
            // Update phone number
            auth.getUserStore().get(user);
            User u = new User(user, auth.getUserStore().get(user).getPasswordHash(), Role.DRIVER, plate, phone);
            auth.getUserStore().put(user, u);
            saveToDatabase();
        }
    }

    // ─────────────────────────────────────────────
    //  SIDE 2: ADMIN & SECURITY CONTROL CENTER
    // ─────────────────────────────────────────────
    private boolean showAdminMenu() {
        System.out.println("\n+----------------------------------------------------+");
        System.out.println("|    SIDE 2: ADMIN & SECURITY ENFORCEMENT PORTAL     |");
        System.out.println("+----------------------------------------------------+");
        System.out.println("|  1. View All Lots & Parking Spaces                 |");
        System.out.println("|  2. Add Parking Lot                                |");
        System.out.println("|  3. Add Parking Space                              |");
        System.out.println("|  4. Set Space to Maintenance                       |");
        System.out.println("|  5. Customer Directory & Emergency Contacts        |");
        System.out.println("|  6. View All Reservations                          |");
        System.out.println("|  7. View All Bills & Revenue Summary               |");
        System.out.println("|  8. View Parking Layout Graph                      |");
        System.out.println("|  9. 🚨 SECURITY ENFORCEMENT & OVERSTAY CENTER       |");
        System.out.println("| 10. Logout                                         |");
        System.out.println("|  0. Exit                                           |");
        System.out.println("+----------------------------------------------------+");
        System.out.print("  Choice: ");
        String choice = sc.nextLine().trim();

        switch (choice) {
            case "1": parking.displayAllLots(); break;
            case "2": adminAddLot(); break;
            case "3": adminAddSpace(); break;
            case "4": adminSetMaintenance(); break;
            case "5": adminCustomerDirectory(); break;
            case "6": reservation.viewAll(); break;
            case "7": adminViewBilling(); break;
            case "8": lotLayoutGraph.displayGraph(); break;
            case "9": adminSecurityCenter(); break;
            case "10": currentUser = null; System.out.println("  Logged out."); break;
            case "0": return false;
            default:  System.out.println("  [!] Invalid option.");
        }
        return true;
    }

    private void adminCustomerDirectory() {
        System.out.println("\n  === CUSTOMER DIRECTORY & EMERGENCY CONTACTS ===");
        var store = auth.getUserStore();
        if (store.isEmpty()) {
            System.out.println("  No users registered.");
            return;
        }
        for (User u : store.values()) {
            if (!u.isAdmin()) {
                System.out.printf("  User: %-12s | Plate: %-12s | Emergency Phone: %s%n",
                        u.getUsername(), u.getVehiclePlate(), u.getPhoneNumber());
            }
        }
    }

    private void adminSecurityCenter() {
        System.out.println("\n  ====================================================");
        System.out.println("  🚨 SECURITY ENFORCEMENT & OVERSTAY CONTROL CENTER");
        System.out.println("  ====================================================");

        List<OverstayIncident> incidents = security.scanOverstayingVehicles(parking, reservation, auth);
        if (incidents.isEmpty()) {
            System.out.println("  [✓] All clear! No overstaying or unauthorized vehicles detected.");
            return;
        }

        System.out.println("  [!] ATTENTION: The following vehicles have exceeded their discharge time:");
        for (int i = 0; i < incidents.size(); i++) {
            OverstayIncident inc = incidents.get(i);
            System.out.printf("  [%d] Plate: %-10s | Space #%d (%s) | Overstay: %d mins | Driver: %s (%s) | Status: %s%n",
                    (i + 1), inc.plateNumber, inc.spaceId, inc.lotName, inc.minutesOverstayed,
                    inc.driverUsername, inc.driverPhone, inc.verificationStatus);
        }

        System.out.println("\n  Security Protocols Available:");
        System.out.println("  1. Trigger 2-Step Driver Verification (Send Emergency OTP)");
        System.out.println("  2. Escalate to Police Hotline (112)");
        System.out.println("  0. Back to Admin Menu");
        System.out.print("  Select Action: ");
        String action = sc.nextLine().trim();

        if (action.equals("1")) {
            System.out.print("  Enter vehicle plate number for 2-Step Verification: ");
            String plate = sc.nextLine().trim().toUpperCase();
            
            // Generate 4-digit OTP
            String simulatedOtp = String.format("%04d", new Random().nextInt(10000));
            System.out.println("\n  [SECURITY SYSTEM] Emergency OTP [" + simulatedOtp + "] sent to driver's phone.");
            System.out.print("  Enter OTP received from driver: ");
            String entered = sc.nextLine().trim();

            String result = security.initiateTwoStepVerification(plate, entered, simulatedOtp);
            System.out.println(result);

        } else if (action.equals("2")) {
            System.out.print("  CONFIRM POLICE ESCALATION — Enter vehicle plate number: ");
            String plate = sc.nextLine().trim().toUpperCase();
            security.escalateToPolice(plate);
        }
    }

    private void adminAddLot() {
        System.out.print("  Lot Name: ");
        String name = sc.nextLine().trim();
        System.out.print("  Location: ");
        String loc = sc.nextLine().trim();
        parking.addLot(name, loc);
    }

    private void adminAddSpace() {
        System.out.print("  Lot ID: ");
        int lotId = intInput();
        System.out.print("  Vehicle Type (CAR / BIKE): ");
        String type = sc.nextLine().trim().toUpperCase();
        System.out.print("  Distance from entrance (metres): ");
        double dist = doubleInput();
        ParkingSpace s = parking.addSpace(lotId, type, dist);
        if (s != null) {
            lotLayoutGraph.addNode(s.getId(), "Space #" + s.getId() + " (" + type + ")");
            lotLayoutGraph.addEdge(100, s.getId(), dist);
        }
    }

    private void adminSetMaintenance() {
        System.out.print("  Space ID to set MAINTENANCE: ");
        int id = intInput();
        parking.setMaintenance(id);
    }

    private void adminViewBilling() {
        System.out.println("\n  === BILLING & REVENUE SUMMARY ===");
        billing.viewAllBills();
        System.out.printf("  Total Revenue Collected: Rs. %.2f (%d bills)%n",
                billing.getTotalRevenue(), billing.getBillCount());
    }

    // ─────────────────────────────────────────────
    //  SIDE 1: USER / DRIVER PORTAL
    // ─────────────────────────────────────────────
    private boolean showDriverMenu() {
        System.out.println("\n+----------------------------------------------------+");
        System.out.println("|  SIDE 1: USER / DRIVER PORTAL [" + String.format("%-16s", currentUser.getUsername()) + "] |");
        System.out.println("+----------------------------------------------------+");
        System.out.println("|  1. View Available Slots                           |");
        System.out.println("|  2. Book a Slot (with time interval)               |");
        System.out.println("|  3. Quick Assign (Nearest Slot Heap Allocation)    |");
        System.out.println("|  4. Navigate to Assigned Space (Dijkstra Algorithm)|");
        System.out.println("|  5. My Reservations                                |");
        System.out.println("|  6. Cancel Last Booking (Undo Stack)               |");
        System.out.println("|  7. Leave Slot & Generate Bill                     |");
        System.out.println("|  8. My Billing History                             |");
        System.out.println("|  9. Logout                                         |");
        System.out.println("|  0. Exit                                           |");
        System.out.println("+----------------------------------------------------+");
        System.out.print("  Choice: ");
        String choice = sc.nextLine().trim();

        switch (choice) {
            case "1": parking.displayAllLots(); break;
            case "2": driverBook(); break;
            case "3": driverQuickAssign(); break;
            case "4": driverNavigate(); break;
            case "5": reservation.viewByPlate(currentUser.getVehiclePlate()); break;
            case "6": reservation.undoLastBooking(parking); saveToDatabase(); break;
            case "7": driverCheckout(); break;
            case "8": billing.viewBillsByPlate(currentUser.getVehiclePlate()); break;
            case "9": currentUser = null; System.out.println("  Logged out."); break;
            case "0": return false;
            default:  System.out.println("  [!] Invalid option.");
        }
        return true;
    }

    private void driverNavigate() {
        System.out.println("\n  === IN-LOT NAVIGATION (DIJKSTRA'S ALGORITHM) ===");
        System.out.print("  Enter target Space ID (1-7): ");
        int targetSpaceId = intInput();
        if (targetSpaceId <= 0) return;

        System.out.println("  Calculating shortest path from Main Entrance (Node 0) to Space #" + targetSpaceId + "...");
        Dijkstra.Result res = Dijkstra.findShortestPath(lotLayoutGraph, 0, targetSpaceId);
        Dijkstra.printPath(lotLayoutGraph, res);
    }

    private void driverCheckout() {
        Bill bill = parking.checkout(currentUser.getVehiclePlate());
        if (bill != null) {
            System.out.println("\n  ====================================================");
            System.out.println("  💳 VALETPULSE ONLINE PAYMENT GATEWAY & SCAN & PAY");
            System.out.println("  ====================================================");
            System.out.printf("  Total Parking Bill Amount: Rs. %.2f%n", bill.getTotalAmount());
            System.out.println("  Select Payment Method:");
            System.out.println("  1. 📱 Scan & Pay UPI (GPay / PhonePe / Paytm / BHIM)");
            System.out.println("  2. 💳 Credit / Debit Card");
            System.out.println("  3. 🏦 Net Banking");
            System.out.println("  4. 💵 Cash at Exit Counter");
            System.out.print("  Choice: ");
            String payChoice = sc.nextLine().trim();

            String method = "UPI / Scan & Pay";
            String txnId = "TXN" + String.format("%08d", (int)(Math.random() * 100000000));

            if (payChoice.equals("1")) {
                method = "UPI / Scan & Pay";
                System.out.println("\n  [SCAN & PAY QR CODE GENERATED]");
                System.out.println("  URI: " + bill.getUpiScanAndPayUri());
                System.out.println("  Scanning QR code via UPI app...");
                System.out.println("  [✓] UPI Payment Received!");
            } else if (payChoice.equals("2")) {
                method = "Credit/Debit Card";
                System.out.print("  Enter Card Number (16 digits): ");
                sc.nextLine();
                System.out.println("  Processing Card Payment...");
                System.out.println("  [✓] Card Charged Successfully!");
            } else if (payChoice.equals("3")) {
                method = "Net Banking";
                System.out.println("  Processing Net Banking Transfer...");
                System.out.println("  [✓] Net Banking Payment Verified!");
            } else {
                method = "Cash at Exit Gate";
                txnId = "CASH-GATE-PASS";
                System.out.println("  [✓] Cash Payment Verified at Exit Counter!");
            }

            bill.markAsPaid(method, txnId);
            bill.printReceipt();
            billing.addBill(bill);
            db.saveBills(java.util.List.of(bill));
            saveToDatabase();
        } else {
            System.out.println("  [!] No active parking session found for your vehicle.");
        }
    }

    private void driverBook() {
        parking.displayAllLots();
        System.out.print("  Enter Space ID to book: ");
        int spaceId = intInput();
        ParkingSpace space = parking.findSpace(spaceId);
        if (space == null) { System.out.println("  [!] Space not found."); return; }

        System.out.print("  Start (dd-MM-yyyy HH:mm): ");
        LocalDateTime start = parseDateTime();
        System.out.print("  End   (dd-MM-yyyy HH:mm): ");
        LocalDateTime end   = parseDateTime();
        if (start == null || end == null || !end.isAfter(start)) {
            System.out.println("  [!] Invalid date range.");
            return;
        }

        int lotId = parking.getLots().stream()
                .filter(l -> l.getSpaces().contains(space))
                .mapToInt(l -> l.getId())
                .findFirst().orElse(-1);

        Reservation res = reservation.book(currentUser.getVehiclePlate(), space, lotId, start, end);
        if (res != null) {
            saveToDatabase();
        }
    }

    private void driverQuickAssign() {
        System.out.print("  Vehicle Type (CAR / BIKE): ");
        String typeStr = sc.nextLine().trim().toUpperCase();
        try {
            VehicleType vt = VehicleType.valueOf(typeStr);
            Vehicle v = new Vehicle(currentUser.getVehiclePlate(), vt, currentUser.getUsername());
            ParkingSpace assigned = parking.assignSlot(v);
            if (assigned != null) {
                System.out.print("\n  [Navigation Prompt] Would you like directions to Space #" + assigned.getId() + "? (y/n): ");
                String navChoice = sc.nextLine().trim();
                if (navChoice.equalsIgnoreCase("y")) {
                    Dijkstra.Result res = Dijkstra.findShortestPath(lotLayoutGraph, 0, assigned.getId());
                    Dijkstra.printPath(lotLayoutGraph, res);
                }
            }
        } catch (IllegalArgumentException e) {
            System.out.println("  [!] Invalid vehicle type.");
        }
    }

    // ─────────────────────────────────────────────
    //  Helpers
    // ─────────────────────────────────────────────
    private void printBanner() {
        System.out.println("+====================================================+");
        System.out.println("|    🅿  VALETPULSE: SMART PARKING & LIVE SECURITY  🅿 |");
        System.out.println("|        Java + Data Structures + Security API       |");
        System.out.println("+====================================================+");
        System.out.println("  Architecture:");
        System.out.println("    * SIDE 1: User/Driver Portal (Booking, Navigation, Billing)");
        System.out.println("    * SIDE 2: Admin/Security Portal (Overstay Check, 2FA, Police Dispatch)");
        System.out.println("  Data Structures & Algorithms:");
        System.out.println("    * HashMap (O(1) User Auth & Incident Registry)");
        System.out.println("    * PriorityQueue (Min-Heap Slot Allocation)");
        System.out.println("    * Graph + Dijkstra (In-Lot Turn-by-Turn Navigation)");
        System.out.println("    * Stack (Undo Last Booking)");
        System.out.println("    * Interval Overlap Algorithm (Conflict-Free Booking)");
        System.out.println("    * File Database Persistence (users, reservations, bills)\n");
    }

    private LocalDateTime parseDateTime() {
        try {
            return LocalDateTime.parse(sc.nextLine().trim(), FMT);
        } catch (DateTimeParseException e) {
            System.out.println("  [!] Bad date format.");
            return null;
        }
    }

    private int intInput() {
        try { return Integer.parseInt(sc.nextLine().trim()); }
        catch (NumberFormatException e) { System.out.println("  [!] Not a number."); return -1; }
    }

    private double doubleInput() {
        try { return Double.parseDouble(sc.nextLine().trim()); }
        catch (NumberFormatException e) { System.out.println("  [!] Not a number."); return 0; }
    }
}
