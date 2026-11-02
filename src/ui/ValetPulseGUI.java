package ui;

import model.*;
import model.User.Role;
import model.Vehicle.VehicleType;
import service.*;
import service.SecurityService.OverstayIncident;
import algorithms.*;
import db.DatabaseManager;
import db.ReportManager;
import java.io.File;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.List;

/**
 * ValetPulse — Java Swing GUI Application
 * Two-sided windowed application:
 *   Side 1: Driver Portal  (quick assign, navigate, bill, pay)
 *   Side 2: Admin Portal   (monitoring, customer contacts, overstay, police dispatch)
 */
public class ValetPulseGUI extends JFrame {

    // ── Services ───────────────────────────────────────────────────────────
    private final AuthService        auth        = new AuthService();
    private final ParkingService     parking     = new ParkingService();
    private final ReservationService reservation = new ReservationService();
    private final BillingService     billing     = new BillingService();
    private final SecurityService    security    = new SecurityService();
    private final DatabaseManager    db          = new DatabaseManager();
    private       Graph              lotGraph;
    private       User               currentUser = null;
    private       ParkingSite        selectedSite;

    // ── Brand Colours ─────────────────────────────────────────────────────
    static final Color RED       = new Color(0xD90429);
    static final Color RED_DARK  = new Color(0xA50320);
    static final Color RED_LIGHT = new Color(0xFFF0F1);
    static final Color BG        = new Color(0xF8FAFC);
    static final Color CARD      = Color.WHITE;
    static final Color TEXT      = new Color(0x0F172A);
    static final Color MUTED     = new Color(0x64748B);
    static final Color GREEN     = new Color(0x059669);
    static final Color AMBER     = new Color(0xD97706);

    static final Font TITLE_FONT   = new Font("SansSerif", Font.BOLD,  24);
    static final Font HEADING_FONT = new Font("SansSerif", Font.BOLD,  15);
    static final Font BODY_FONT    = new Font("SansSerif", Font.PLAIN, 13);
    static final Font SMALL_FONT   = new Font("SansSerif", Font.PLAIN, 11);
    static final Font MONO_FONT    = new Font("Monospaced", Font.BOLD, 12);

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    // ── Card layout ───────────────────────────────────────────────────────
    private final CardLayout cards = new CardLayout();
    private final JPanel     root  = new JPanel(cards);

    // ── Panel-level components that need refresh ──────────────────────────
    private JLabel          driverWelcomeLbl;
    private JLabel          slotsFreeLbl;
    private JTextArea       driverLogArea;
    private DefaultTableModel driverSlotModel;

    private JLabel          revenueLbl;
    private JTextArea       adminLogArea;
    private DefaultTableModel adminSlotModel;

    private String          lastNotifiedOtp = null;
    private boolean         lastNotifiedVerified = false;

    // ════════════════════════════════════════════════════════════════════
    public ValetPulseGUI() {
        super("ValetPulse — Smart Parking & Live Security");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1060, 700);
        setMinimumSize(new Dimension(860, 600));
        setLocationRelativeTo(null);

        initData();

        root.setBackground(BG);
        root.add(buildSplash(),    "SPLASH");
        root.add(buildLogin(),     "LOGIN");
        root.add(buildRegister(),  "REGISTER");
        root.add(buildDriver(),    "DRIVER");
        root.add(buildAdmin(),     "ADMIN");

        setContentPane(root);
        cards.show(root, "SPLASH");

        javax.swing.Timer t = new javax.swing.Timer(2400, e -> cards.show(root, "LOGIN"));
        t.setRepeats(false);
        t.start();

        // 3-Second Driver Security OTP Poll Timer
        javax.swing.Timer otpPollTimer = new javax.swing.Timer(3000, e -> checkDriverOtpChallenge());
        otpPollTimer.start();
    }

    // ════════════════════════════════════════════════════════════════════
    //  DATA INIT
    // ════════════════════════════════════════════════════════════════════
    private void initData() {
        var users = db.loadUsers();
        if (!users.isEmpty()) auth.setUserStore(users);

        var bills = db.loadBills();
        bills.forEach(billing::addBill);
        var reservations = db.loadReservations();
        if (!reservations.isEmpty()) reservation.setReservations(reservations);

        selectedSite = db.loadParkingSite();
        if (selectedSite != null) configureSelectedSite(selectedSite);
    }

    private void persist() {
        db.saveUsers(auth.getUserStore());
        db.saveBills(billing.getAllBills());
        db.saveReservations(reservation.getAllReservations());
        db.saveParkingSessions(parking.getLots());
    }

    /** Builds the Driver portal from the site capacity created in Captain. */
    private void configureSelectedSite(ParkingSite site) {
        selectedSite = site;
        parking.configureSite(site);
        parking.restoreParkingSessions(db.loadParkingSessions());

        lotGraph = new Graph();
        lotGraph.addNode(0, "Entrance — " + site.getName());
        lotGraph.addNode(100, "Parking Junction");
        lotGraph.addEdge(0, 100, 5.0);
        for (ParkingLot lot : parking.getLots()) {
            for (ParkingSpace space : lot.getSpaces()) {
                lotGraph.addNode(space.getId(), "Space #" + space.getId() + " (" + space.getType() + ")");
                lotGraph.addEdge(100, space.getId(), Math.max(1.0, space.getDistanceFromEntrance() - 5.0));
            }
        }
    }

    /** Lets a driver choose the parking destination published by Captain. */
    private boolean chooseParkingDestination() {
        ParkingSite available = db.loadParkingSite();
        if (available == null) {
            warn("No parking destination is available yet.\n\nOpen ValetPulse Captain first and complete the mall/parking setup.");
            return false;
        }
        String[] options = {available.getName() + " — " + available.getLocation()
                + " (" + available.getCarSlots() + " car, " + available.getBikeSlots() + " bike slots)"};
        int choice = JOptionPane.showOptionDialog(this,
                "Choose your parking destination:", "Available ValetPulse Parking",
                JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]);
        if (choice < 0) return false;
        configureSelectedSite(available);
        return true;
    }

    // ════════════════════════════════════════════════════════════════════
    //  SPLASH
    // ════════════════════════════════════════════════════════════════════
    private JPanel buildSplash() {
        JPanel p = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setPaint(new GradientPaint(0, 0, RED, getWidth(), getHeight(), RED_DARK));
                g2.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0; gc.insets = new Insets(8, 0, 8, 0);

        JLabel logo = label("  ValetPulse", new Font("SansSerif", Font.BOLD, 48), Color.WHITE);
        JLabel tag  = label("Smart Parking.  Live Security.", new Font("SansSerif", Font.PLAIN, 18), new Color(0xFFCDD2));
        JLabel sub  = label("Initialising…", SMALL_FONT, new Color(0xFFCDD2));

        gc.gridy = 0; p.add(logo, gc);
        gc.gridy = 1; p.add(tag,  gc);
        gc.gridy = 2; gc.insets = new Insets(30, 0, 0, 0);
        p.add(sub, gc);
        return p;
    }

    // ════════════════════════════════════════════════════════════════════
    //  LOGIN
    // ════════════════════════════════════════════════════════════════════
    private JPanel buildLogin() {
        JPanel outer = centreWrapper();
        JPanel card  = floatingCard(380, 440);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(36, 44, 36, 44));

        JLabel err    = centreLabel(" ", SMALL_FONT, Color.RED);
        JTextField  uf = inputField("Username");
        JPasswordField pf = passField("Password");
        JButton login  = redBtn("Login");
        JButton reg    = linkBtn("New driver? Register here");

        login.addActionListener(e -> {
            User found = auth.login(uf.getText().trim(), new String(pf.getPassword()));
            if (found == null) { err.setText("Invalid username or password."); return; }
            currentUser = found;
            err.setText(" "); uf.setText(""); pf.setText("");
            if (found.getRole() == Role.ADMIN) {
                refreshAdminView(); cards.show(root, "ADMIN");
            } else {
                if (!chooseParkingDestination()) return;
                refreshDriverView(); cards.show(root, "DRIVER");
            }
        });
        reg.addActionListener(e -> cards.show(root, "REGISTER"));

        card.add(centreLabel("ValetPulse", TITLE_FONT, RED));
        card.add(Box.createVerticalStrut(2));
        card.add(centreLabel("Sign in to your account", BODY_FONT, MUTED));
        card.add(Box.createVerticalStrut(26));
        card.add(fieldLabel("Username")); card.add(Box.createVerticalStrut(4)); card.add(uf);
        card.add(Box.createVerticalStrut(14));
        card.add(fieldLabel("Password")); card.add(Box.createVerticalStrut(4)); card.add(pf);
        card.add(Box.createVerticalStrut(10)); card.add(err);
        card.add(Box.createVerticalStrut(6));  card.add(login);
        card.add(Box.createVerticalStrut(12)); card.add(reg);

        outer.add(card);
        return outer;
    }

    // ════════════════════════════════════════════════════════════════════
    //  REGISTER
    // ════════════════════════════════════════════════════════════════════
    private JPanel buildRegister() {
        JPanel outer = centreWrapper();
        JPanel card  = floatingCard(400, 530);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(30, 44, 30, 44));

        JLabel err  = centreLabel(" ", SMALL_FONT, Color.RED);
        JTextField  uf = inputField("Choose a username");
        JPasswordField pf = passField("Choose a password");
        JTextField  plf = inputField("Vehicle Plate (e.g. TN09VP2024)");
        JTextField  phf = inputField("Emergency Phone (+91-XXXXXXXXXX)");

        JButton create = redBtn("Create Account");
        JButton back   = linkBtn("← Back to Login");

        create.addActionListener(e -> {
            String u = uf.getText().trim();
            String p = new String(pf.getPassword());
            String pl = plf.getText().trim().toUpperCase();
            String ph = phf.getText().trim();
            if (u.isEmpty() || p.isEmpty() || pl.isEmpty()) {
                err.setText("Username, password and plate are required."); return;
            }
            boolean ok = auth.register(u, p, Role.DRIVER, pl);
            if (!ok) { err.setText("Username already taken."); return; }
            // set phone
            User created = auth.login(u, p);
            if (created != null && !ph.isEmpty()) created.setPhoneNumber(ph);
            persist();
            err.setText(" ");
            uf.setText(""); pf.setText(""); plf.setText(""); phf.setText("");
            info("Account created!\nPlease login with your new credentials.");
            cards.show(root, "LOGIN");
        });
        back.addActionListener(e -> cards.show(root, "LOGIN"));

        card.add(centreLabel("Create Driver Account", TITLE_FONT, TEXT));
        card.add(Box.createVerticalStrut(20));
        card.add(fieldLabel("Username"));       card.add(Box.createVerticalStrut(4)); card.add(uf);
        card.add(Box.createVerticalStrut(12));
        card.add(fieldLabel("Password"));       card.add(Box.createVerticalStrut(4)); card.add(pf);
        card.add(Box.createVerticalStrut(12));
        card.add(fieldLabel("Vehicle Plate"));  card.add(Box.createVerticalStrut(4)); card.add(plf);
        card.add(Box.createVerticalStrut(12));
        card.add(fieldLabel("Emergency Phone")); card.add(Box.createVerticalStrut(4)); card.add(phf);
        card.add(Box.createVerticalStrut(10));  card.add(err);
        card.add(Box.createVerticalStrut(6));   card.add(create);
        card.add(Box.createVerticalStrut(10));  card.add(back);

        outer.add(card);
        return outer;
    }

    // ════════════════════════════════════════════════════════════════════
    //  DRIVER PORTAL
    // ════════════════════════════════════════════════════════════════════
    private JPanel buildDriver() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(BG);

        // Top bar
        JPanel bar = topBar("  SIDE 1 — DRIVER PORTAL");
        driverWelcomeLbl = label("", SMALL_FONT, new Color(0xFFCDD2));
        JButton logout = ghostBtn("Logout");
        logout.addActionListener(e -> { currentUser = null; cards.show(root, "LOGIN"); });
        bar.add(driverWelcomeLbl, BorderLayout.EAST);
        bar.add(logout,           BorderLayout.WEST);

        // Sidebar
        JPanel side = sidebar();
        slotsFreeLbl = label("  — slots free", SMALL_FONT, GREEN);
        slotsFreeLbl.setAlignmentX(LEFT_ALIGNMENT);

        String[] acts = {
            "🔄  Refresh Slots",
            "⚡  Quick Assign — CAR",
            "🏍  Quick Assign — BIKE",
            "💰  Checkout & Pay",
            "🔑  Security OTP",
            "📜  My Bill History",
            "🗺  Navigate to My Slot",
            "📋  My Reservations",
            "↩  Undo Last Booking"
        };
        side.add(sectionLbl("ACTIONS")); side.add(Box.createVerticalStrut(8));
        side.add(slotsFreeLbl);          side.add(Box.createVerticalStrut(14));
        for (String a : acts) {
            JButton b = sideBtn(a);
            b.addActionListener(e -> driverAction(a));
            side.add(b); side.add(Box.createVerticalStrut(5));
        }
        side.add(Box.createVerticalGlue());

        // Slot table
        String[] cols = {"Space#", "Type", "Status", "Distance", "Plate", "Since"};
        driverSlotModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tbl = styledTable(driverSlotModel);
        JScrollPane tblScroll = new JScrollPane(tbl);

        // Log area
        driverLogArea = logArea();
        JScrollPane logScroll = new JScrollPane(driverLogArea);
        logScroll.setPreferredSize(new Dimension(0, 155));
        logScroll.setBorder(titledBorder(" Activity Log "));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tblScroll, logScroll);
        split.setDividerLocation(330); split.setDividerSize(4);
        split.setBorder(new EmptyBorder(12, 12, 12, 12));

        p.add(bar, BorderLayout.NORTH);
        p.add(side, BorderLayout.WEST);
        p.add(split, BorderLayout.CENTER);
        return p;
    }

    private void refreshDriverView() {
        if (currentUser == null) return;
        ParkingSite available = db.loadParkingSite();
        if (available == null) return;
        if (selectedSite == null || !available.toString().equals(selectedSite.toString())) {
            configureSelectedSite(available);
        } else {
            parking.restoreParkingSessions(db.loadParkingSessions());
        }
        driverWelcomeLbl.setText("  " + currentUser.getUsername()
            + "  |  " + currentUser.getVehiclePlate() + "  |  " + selectedSite.getName() + "  ");
        refreshDriverTable();
        dLog("> Welcome, " + currentUser.getUsername() + "! Session started.");
    }

    private void refreshDriverTable() {
        driverSlotModel.setRowCount(0);
        int free = 0;
        for (ParkingLot lot : parking.getLots()) {
            for (ParkingSpace s : lot.getSpaces()) {
                String since = s.getOccupiedSince() != null ? s.getOccupiedSince().format(FMT) : "—";
                String plate = s.getOccupiedByPlate() != null ? s.getOccupiedByPlate() : "—";
                driverSlotModel.addRow(new Object[]{
                    "#" + s.getId(), s.getType(),
                    s.isFree() ? "FREE" : s.getStatus().name(),
                    s.getDistanceFromEntrance() + "m", plate, since
                });
                if (s.isFree()) free++;
            }
        }
        slotsFreeLbl.setText("  " + free + " slot" + (free == 1 ? "" : "s") + " free");
    }

    private void driverAction(String a) {
        if      (a.startsWith("🔄")) { parking.restoreParkingSessions(db.loadParkingSessions()); refreshDriverTable(); dLog("> Slots refreshed."); }
        else if (a.startsWith("⚡")) quickAssign("CAR");
        else if (a.startsWith("🏍")) quickAssign("BIKE");
        else if (a.startsWith("💰")) doCheckout();
        else if (a.startsWith("🔑")) showMySecurityOtp();
        else if (a.startsWith("📜")) showMyBills();
        else if (a.startsWith("🗺")) doNavigate();
        else if (a.startsWith("📋")) showMyReservations();
        else if (a.startsWith("↩")) doUndo();
    }

    private void quickAssign(String type) {
        try {
            if (selectedSite == null && !chooseParkingDestination()) return;
            // Always allocate against the latest shared snapshot, not stale local memory.
            parking.restoreParkingSessions(db.loadParkingSessions());
            
            String plate = currentUser.getVehiclePlate();
            if (parking.hasActiveSlot(plate)) {
                ParkingSpace active = parking.getOccupiedSpaceByPlate(plate);
                warn("🚫 ACTIVE VEHICLE DETECTED!\n\n"
                    + "Your vehicle (" + plate + ") is already parked in Space #" + (active != null ? active.getId() : "N/A") + ".\n\n"
                    + "A driver cannot assign more than 1 vehicle / slot at a time.\n"
                    + "Please checkout and pay for your current slot before assigning another.");
                return;
            }

            Vehicle v = new Vehicle(plate,
                                    VehicleType.valueOf(type),
                                    currentUser.getUsername());
            ParkingSpace s = parking.assignSlot(v);
            if (s == null) { warn("No " + type + " slot available right now."); return; }

            Dijkstra.Result nav = Dijkstra.findShortestPath(lotGraph, 0, s.getId());
            String route = nav != null && nav.found
                ? nav.path.toString().replace("[","").replace("]","").replace(",", " →")
                : "N/A";

            dLog("> " + selectedSite.getName() + ": assigned Space #" + s.getId()
                    + " (" + type + ") — " + s.getDistanceFromEntrance() + "m");
            dLog("> Route: " + route);
            refreshDriverTable();
            persist();

            info(selectedSite.getName() + " — Space #" + s.getId() + " assigned!\n\n"
               + "Type     : " + type + "\n"
               + "Distance : " + s.getDistanceFromEntrance() + "m\n\n"
               + "Route:\n" + route);
        } catch (Exception ex) { error("Error: " + ex.getMessage()); }
    }

    private void doCheckout() {
        parking.restoreParkingSessions(db.loadParkingSessions());
        // Check if this user has an occupied slot
        String plate = currentUser.getVehiclePlate();
        boolean hasSlot = false;
        for (ParkingLot lot : parking.getLots())
            for (ParkingSpace s : lot.getSpaces())
                if (!s.isFree() && plate.equals(s.getOccupiedByPlate())) hasSlot = true;

        if (!hasSlot) { warn("No active slot found for your vehicle (" + plate + ")."); return; }

        Bill bill = parking.checkout(plate);
        if (bill == null) { warn("Checkout failed."); return; }

        dLog("> Checkout: Space freed. Bill Rs. " + String.format("%.2f", bill.getTotalAmount()));

        String[] methods = {"UPI / GPay / PhonePe / Paytm", "Credit / Debit Card", "Net Banking", "Cash at Counter"};
        int choice = JOptionPane.showOptionDialog(this,
            "  Bill Amount: Rs. " + String.format("%.2f", bill.getTotalAmount())
            + "\n\n  Select payment method:",
            "ValetPulse Payment Gateway", JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, methods, methods[0]);

        if (choice < 0) {
            parking.rollbackCheckout(bill);
            persist();
            refreshDriverTable();
            warn("Checkout cancelled — your slot remains occupied.");
            return;
        }
        String[] mNames = {"UPI / Scan & Pay", "Credit/Debit Card", "Net Banking", "Cash"};
        String txn = "TXN" + (10000000 + new Random().nextInt(90000000));
        bill.markAsPaid(mNames[choice], txn);
        billing.addBill(bill);
        persist();
        refreshDriverTable();
        dLog("> PAID via " + mNames[choice] + " | TXN: " + txn);

        showReceipt(bill);
    }

    private void showReceipt(Bill b) {
        String nl = "\n";
        String r =
            "  ╔═══════════════════════════════════════╗" + nl +
            "  ║    VALETPULSE INVOICE & GATE PASS     ║" + nl +
            "  ╠═══════════════════════════════════════╣" + nl +
            "  ║  Bill No  : BILL-" + String.format("%04d", b.getBillId()) + "                  ║" + nl +
            "  ║  Vehicle  : " + b.getPlateNumber() + " (" + b.getVehicleType() + ")" + nl +
            "  ║  Space    : #" + b.getSpaceId() + nl +
            "  ╠═══════════════════════════════════════╣" + nl +
            "  ║  Check-In : " + b.getCheckIn().format(FMT) + nl +
            "  ║  Check-Out: " + b.getCheckOut().format(FMT) + nl +
            "  ║  Duration : " + b.getTotalMinutes() + " min" + nl +
            "  ╠═══════════════════════════════════════╣" + nl +
            "  ║  Rate     : Rs." + String.format("%.2f", b.getRatePerHour()) + " / hr" + nl +
            "  ║  TOTAL    : Rs." + String.format("%.2f", b.getTotalAmount()) + nl +
            "  ╠═══════════════════════════════════════╣" + nl +
            "  ║  STATUS   : PAID (" + b.getPaymentMethod() + ")" + nl +
            "  ║  TXN ID   : " + b.getTransactionId() + nl +
            "  ║  GATE PASS: " + b.getGatePassCode() + nl +
            "  ╚═══════════════════════════════════════╝";

        JTextArea ta = new JTextArea(r);
        ta.setFont(MONO_FONT); ta.setEditable(false);
        ta.setBackground(new Color(0x0F172A));
        ta.setForeground(new Color(0x4ADE80));
        ta.setBorder(new EmptyBorder(10, 10, 10, 10));
        JOptionPane.showMessageDialog(this, new JScrollPane(ta),
            "Payment Successful", JOptionPane.PLAIN_MESSAGE);
    }

    private void showMyBills() {
        List<Bill> all = billing.getAllBills();
        String plate = currentUser.getVehiclePlate();
        StringBuilder sb = new StringBuilder();
        double total = 0;
        int count = 0;
        List<Bill> userBills = new ArrayList<>();
        for (Bill b : all) {
            if (plate.equals(b.getPlateNumber())) {
                userBills.add(b);
                sb.append("BILL-").append(String.format("%04d", b.getBillId()))
                  .append("  Rs.").append(String.format("%.2f", b.getTotalAmount()))
                  .append("  ").append(b.getPaymentStatus()).append("\n");
                total += b.getTotalAmount();
                count++;
            }
        }
        if (count == 0) { info("No billing history for " + plate); return; }
        sb.append("\n─────────────────────────────\n");
        sb.append("Total spent: Rs.").append(String.format("%.2f", total));

        int choice = JOptionPane.showOptionDialog(this,
            "Billing History — " + plate + "\n\n" + sb,
            "My Billing History",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.INFORMATION_MESSAGE,
            null,
            new String[]{"📄 Export Expense Report", "Close"},
            "Close");

        if (choice == 0) {
            exportDriverReport(userBills);
        }
        dLog("> Viewed " + count + " bill(s).");
    }

    private void exportDriverReport(List<Bill> userBills) {
        try {
            ReportManager rm = db.getReportManager();
            File file = rm.exportRevenueReportHtml(userBills, selectedSite);
            JOptionPane.showMessageDialog(this,
                "✅ Personal Parking Expense Report Generated!\n\nFile:\n" + file.getAbsolutePath(),
                "Expense Report Exported", JOptionPane.INFORMATION_MESSAGE);
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(file.toURI());
        } catch (Exception ex) {
            warn("Could not export report: " + ex.getMessage());
        }
    }

    private void doNavigate() {
        parking.restoreParkingSessions(db.loadParkingSessions());
        String plate = currentUser.getVehiclePlate();
        for (ParkingLot lot : parking.getLots())
            for (ParkingSpace s : lot.getSpaces())
                if (!s.isFree() && plate.equals(s.getOccupiedByPlate())) {
                    Dijkstra.Result nav = Dijkstra.findShortestPath(lotGraph, 0, s.getId());
                    String route = nav != null && nav.found
                        ? nav.path.toString().replace("[","").replace("]","").replace(",", " →")
                        : "N/A";
                    double dist = nav != null ? nav.totalDistance : 0;
                    dLog("> Navigation to Space #" + s.getId() + " — " + dist + "m");
                    info("Navigation to Space #" + s.getId()
                       + "\n\nRoute:\n" + route
                       + "\n\nTotal Distance: " + dist + "m");
                    return;
                }
        warn("No active slot assigned to your vehicle.");
    }

    private void showMyReservations() {
        List<Reservation> all = reservation.getAllReservations();
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (Reservation r : all) {
            if (currentUser.getVehiclePlate().equalsIgnoreCase(r.getPlateNumber())) {
                sb.append("• Space #").append(r.getSpaceId())
                  .append("  ").append(r.getStart().format(FMT))
                  .append(" → ").append(r.getEnd().format(FMT)).append("\n");
                count++;
            }
        }
        if (count == 0) info("No active reservations.");
        else info("Your Reservations (" + count + "):\n\n" + sb);
    }

    private void doUndo() {
        Reservation last = reservation.undoLastReservation();
        if (last == null) { warn("Nothing to undo."); return; }
        dLog("> Undo: Reservation for Space #" + last.getSpaceId() + " cancelled.");
        persist();
        info("Last booking cancelled successfully.");
    }

    private void showMySecurityOtp() {
        if (currentUser == null) return;
        String plate = currentUser.getVehiclePlate();
        if (plate == null || plate.isBlank()) {
            warn("No vehicle plate registered to your account.");
            return;
        }
        DatabaseManager.OtpChallenge challenge = db.getOtpForPlate(plate);
        if (challenge == null) {
            info("No security OTP challenge has been issued by the Captain for " + plate + ".");
            return;
        }

        if (challenge.isVerified()) {
            JOptionPane.showMessageDialog(this,
                "✅ VEHICLE VERIFIED SAFE\n\n"
                + "Vehicle Plate : " + challenge.getPlateNumber() + "\n"
                + "Status        : VERIFIED BY CAPTAIN\n"
                + "Matched Code  : " + challenge.getOtpCode() + "\n\n"
                + "Your vehicle has been cleared by the Captain.",
                "Security Status - ValetPulse",
                JOptionPane.INFORMATION_MESSAGE);
        } else if (challenge.isPending()) {
            JOptionPane.showMessageDialog(this,
                "🔑 CAPTAIN 2-STEP VERIFICATION OTP\n\n"
                + "Vehicle Plate : " + challenge.getPlateNumber() + "\n"
                + "Your OTP Code : " + challenge.getOtpCode() + "\n\n"
                + "⚠️ Tell this 6-digit code to the Captain / Guard.\n"
                + "Verification completes only when the Captain inputs this matching code.",
                "Pending Verification OTP - ValetPulse",
                JOptionPane.WARNING_MESSAGE);
        } else {
            warn("OTP status for " + plate + ": " + challenge.getStatus());
        }
    }

    private void checkDriverOtpChallenge() {
        if (currentUser == null || currentUser.getRole() != Role.DRIVER) return;
        String plate = currentUser.getVehiclePlate();
        if (plate == null || plate.isBlank()) return;

        DatabaseManager.OtpChallenge challenge = db.getOtpForPlate(plate);
        if (challenge == null) return;

        if (challenge.isPending() && !challenge.getOtpCode().equals(lastNotifiedOtp)) {
            lastNotifiedOtp = challenge.getOtpCode();
            lastNotifiedVerified = false;
            dLog("> 🔑 Captain dispatched Security OTP: " + challenge.getOtpCode());
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(this,
                    "🔑 CAPTAIN 2-STEP VERIFICATION REQUEST\n\n"
                    + "Vehicle Plate : " + challenge.getPlateNumber() + "\n"
                    + "Your OTP Code : " + challenge.getOtpCode() + "\n\n"
                    + "Give this 6-digit number to the Captain / Guard.\n"
                    + "Status: AWAITING CAPTAIN MATCH",
                    "Security Verification Code",
                    JOptionPane.INFORMATION_MESSAGE);
            });
        } else if (challenge.isVerified() && !lastNotifiedVerified && challenge.getOtpCode().equals(lastNotifiedOtp)) {
            lastNotifiedVerified = true;
            dLog("> ✅ Captain verified matching OTP! Vehicle cleared safe.");
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(this,
                    "✅ VERIFICATION COMPLETE\n\n"
                    + "Captain entered the matching OTP code (" + challenge.getOtpCode() + ").\n"
                    + "Your vehicle " + challenge.getPlateNumber() + " is now VERIFIED SAFE!",
                    "Verification Successful",
                    JOptionPane.INFORMATION_MESSAGE);
            });
        }
    }

    private void dLog(String msg) {
        driverLogArea.append(ts() + msg + "\n");
        driverLogArea.setCaretPosition(driverLogArea.getDocument().getLength());
    }

    // ════════════════════════════════════════════════════════════════════
    //  ADMIN PORTAL
    // ════════════════════════════════════════════════════════════════════
    private JPanel buildAdmin() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(BG);

        JPanel bar = topBar("  SIDE 2 — ADMIN & SECURITY PORTAL");
        JButton logout = ghostBtn("Logout");
        logout.addActionListener(e -> { currentUser = null; cards.show(root, "LOGIN"); });
        bar.add(logout, BorderLayout.WEST);

        // Sidebar
        JPanel side = sidebar();
        revenueLbl = label("  Revenue: Rs. 0.00", SMALL_FONT, GREEN);
        revenueLbl.setAlignmentX(LEFT_ALIGNMENT);

        String[] acts = {
            "🔄  Refresh All",
            "📊  Revenue Summary",
            "👥  Customer Directory",
            "📋  All Reservations",
            "🔧  Add Parking Space",
            "🚧  Set Maintenance",
            "📡  Scan Overstay",
            "🔑  2-Step Verify",
            "🚨  Police Dispatch"
        };
        side.add(sectionLbl("ADMIN ACTIONS")); side.add(Box.createVerticalStrut(8));
        side.add(revenueLbl);                  side.add(Box.createVerticalStrut(14));
        for (String a : acts) {
            JButton b = sideBtn(a);
            b.addActionListener(e -> adminAction(a));
            side.add(b); side.add(Box.createVerticalStrut(5));
        }
        side.add(Box.createVerticalGlue());

        // Table
        String[] cols = {"Space#", "Lot", "Type", "Status", "Dist", "Plate", "Since", "Overstay"};
        adminSlotModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tbl = styledTable(adminSlotModel);
        tbl.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int row, int col) {
                Component c = super.getTableCellRendererComponent(t,v,sel,foc,row,col);
                String overstay = String.valueOf(t.getValueAt(row, 7));
                String status   = String.valueOf(t.getValueAt(row, 3));
                c.setBackground(
                    "YES".equals(overstay)     ? new Color(0xFFF3CD) :
                    "OCCUPIED".equals(status)  ? new Color(0xFEE2E2) :
                    sel                        ? RED_LIGHT : Color.WHITE);
                return c;
            }
        });
        JScrollPane tblScroll = new JScrollPane(tbl);

        adminLogArea = logArea();
        JScrollPane logScroll = new JScrollPane(adminLogArea);
        logScroll.setPreferredSize(new Dimension(0, 155));
        logScroll.setBorder(titledBorder(" Security Log "));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tblScroll, logScroll);
        split.setDividerLocation(310); split.setDividerSize(4);
        split.setBorder(new EmptyBorder(12,12,12,12));

        p.add(bar, BorderLayout.NORTH);
        p.add(side, BorderLayout.WEST);
        p.add(split, BorderLayout.CENTER);
        return p;
    }

    private void refreshAdminView() {
        refreshAdminTable();
        aLog("> Admin session started.");
    }

    private void refreshAdminTable() {
        adminSlotModel.setRowCount(0);
        LocalDateTime now = LocalDateTime.now();
        for (ParkingLot lot : parking.getLots()) {
            for (ParkingSpace s : lot.getSpaces()) {
                boolean over = !s.isFree() && s.getOccupiedSince() != null
                    && java.time.Duration.between(s.getOccupiedSince(), now).toMinutes() > 120;
                String since = s.getOccupiedSince() != null ? s.getOccupiedSince().format(FMT) : "—";
                String plate = s.getOccupiedByPlate() != null ? s.getOccupiedByPlate() : "—";
                adminSlotModel.addRow(new Object[]{
                    "#" + s.getId(), lot.getName(), s.getType(),
                    s.isFree() ? "FREE" : s.getStatus().name(),
                    s.getDistanceFromEntrance() + "m", plate, since, over ? "YES" : "NO"
                });
            }
        }
        revenueLbl.setText("  Revenue: Rs. " + String.format("%.2f", billing.getTotalRevenue()));
    }

    private void adminAction(String a) {
        if      (a.startsWith("🔄")) { refreshAdminTable(); aLog("> Refreshed."); }
        else if (a.startsWith("📊")) showRevenue();
        else if (a.startsWith("👥")) showCustomers();
        else if (a.startsWith("📋")) showAllReservations();
        else if (a.startsWith("🔧")) addSpace();
        else if (a.startsWith("🚧")) setMaint();
        else if (a.startsWith("📡")) scanOverstay();
        else if (a.startsWith("🔑")) twoStep();
        else if (a.startsWith("🚨")) policeAlert();
    }

    private void showRevenue() {
        List<Bill> bills = billing.getAllBills();
        long paid = bills.stream().filter(b -> "PAID".equals(b.getPaymentStatus())).count();
        double total = billing.getTotalRevenue();
        StringBuilder sb = new StringBuilder();
        sb.append("Total Bills   : ").append(bills.size()).append("\n");
        sb.append("Paid          : ").append(paid).append("\n");
        sb.append("Pending       : ").append(bills.size() - paid).append("\n");
        sb.append("─────────────────────────────────\n");
        sb.append("Total Revenue : Rs.").append(String.format("%.2f", total)).append("\n\n");
        int show = Math.min(5, bills.size());
        if (show > 0) {
            sb.append("Recent:\n");
            for (int i = bills.size() - 1; i >= bills.size() - show; i--) {
                Bill b = bills.get(i);
                sb.append("  BILL-").append(String.format("%04d", b.getBillId()))
                  .append("  ").append(b.getPlateNumber())
                  .append("  Rs.").append(String.format("%.2f", b.getTotalAmount()))
                  .append("  ").append(b.getPaymentStatus()).append("\n");
            }
        }
        info("Revenue Summary\n\n" + sb);
        aLog("> Revenue summary viewed. Total: Rs." + String.format("%.2f", total));
    }

    private void showCustomers() {
        StringBuilder sb = new StringBuilder();
        int count = 0;
        for (User u : auth.getUserStore().values()) {
            if (u.getRole() == Role.DRIVER) {
                sb.append("  ").append(u.getUsername())
                  .append("    Plate: ").append(u.getVehiclePlate())
                  .append("    Phone: ").append(u.getPhoneNumber()).append("\n");
                count++;
            }
        }
        if (count == 0) sb.append("No drivers registered yet.");
        info("Customer Directory (" + count + " drivers)\n\n" + sb);
        aLog("> Customer directory viewed.");
    }

    private void showAllReservations() {
        List<Reservation> all = reservation.getAllReservations();
        if (all.isEmpty()) { info("No reservations found."); return; }
        StringBuilder sb = new StringBuilder();
        for (Reservation r : all) {
            sb.append("  Space #").append(r.getSpaceId())
              .append("  ").append(r.getPlateNumber())
              .append("  ").append(r.getStart().format(FMT))
              .append(" → ").append(r.getEnd().format(FMT)).append("\n");
        }
        info("All Reservations (" + all.size() + "):\n\n" + sb);
    }

    private void addSpace() {
        List<ParkingLot> lots = parking.getLots();
        String[] lotOpts = lots.stream()
            .map(l -> l.getId() + " — " + l.getName()).toArray(String[]::new);
        if (lotOpts.length == 0) { warn("No lots available."); return; }
        String lotChosen = (String) JOptionPane.showInputDialog(this,
            "Select Lot:", "Add Space", JOptionPane.PLAIN_MESSAGE, null, lotOpts, lotOpts[0]);
        if (lotChosen == null) return;
        int lotId = Integer.parseInt(lotChosen.split(" — ")[0]);

        String[] types = {"CAR", "BIKE"};
        String type = (String) JOptionPane.showInputDialog(this,
            "Vehicle Type:", "Add Space", JOptionPane.PLAIN_MESSAGE, null, types, types[0]);
        if (type == null) return;

        String distStr = JOptionPane.showInputDialog(this, "Distance from entrance (metres):");
        if (distStr == null) return;
        try {
            double dist = Double.parseDouble(distStr.trim());
            ParkingSpace s = parking.addSpace(lotId, type, dist);
            if (s != null) {
                lotGraph.addNode(s.getId(), "Space #" + s.getId() + " (" + type + ")");
                lotGraph.addEdge(100, s.getId(), dist);
                aLog("> Added Space #" + s.getId() + " (" + type + ") to Lot " + lotId);
                refreshAdminTable();
                info("Space #" + s.getId() + " added to " + lotChosen.split(" — ")[1] + "!");
            }
        } catch (NumberFormatException ex) { error("Invalid distance value."); }
    }

    private void setMaint() {
        String inp = JOptionPane.showInputDialog(this, "Enter Space # for Maintenance:");
        if (inp == null) return;
        try {
            int id = Integer.parseInt(inp.trim().replace("#",""));
            parking.setMaintenance(id);
            aLog("> Space #" + id + " set to MAINTENANCE.");
            refreshAdminTable();
            info("Space #" + id + " is now under maintenance.");
        } catch (NumberFormatException ex) { error("Invalid space number."); }
    }

    private void scanOverstay() {
        List<OverstayIncident> incidents =
            security.scanOverstayingVehicles(parking, reservation, auth);
        if (incidents.isEmpty()) {
            aLog("> Overstay scan: All clear.");
            info("All Clear!\n\nNo overstaying or unauthorized vehicles detected.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (OverstayIncident inc : incidents) {
            sb.append("  Plate: ").append(inc.plateNumber)
              .append("  Space #").append(inc.spaceId)
              .append("  +").append(inc.minutesOverstayed).append(" min over\n");
        }
        aLog("> Overstay scan: " + incidents.size() + " violation(s)!");
        refreshAdminTable();
        warn("Overstay Violations Detected!\n\n" + sb
           + "\nUse '2-Step Verify' to initiate contact.");
    }

    private void twoStep() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate to verify:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();

        String otp = String.valueOf(100000 + new Random().nextInt(900000));
        String phone = "+91-9876543210";
        for (User u : auth.getUserStore().values())
            if (plate.equals(u.getVehiclePlate())) { phone = u.getPhoneNumber(); break; }

        aLog("> 2-Step Verify started — " + plate + " | OTP: " + otp);
        info("2-Step Verification\n\n"
           + "Vehicle : " + plate + "\n"
           + "SMS sent to: " + phone + "\n"
           + "OTP Code: " + otp + "\n\n"
           + "(In production, OTP is sent via Twilio SMS)");

        String entered = JOptionPane.showInputDialog(this, "Enter OTP to verify identity:");
        if (entered == null) return;
        String result = security.initiateTwoStepVerification(plate, entered.trim(), otp);
        if (result.contains("SUCCESSFUL")) {
            aLog("> 2-Step: CONFIRMED for " + plate);
            info("Identity Confirmed!\n\nDriver has been verified successfully.");
        } else {
            aLog("> 2-Step: FAILED for " + plate + " — escalating.");
            warn("Verification FAILED!\n\nOTP mismatch. Consider escalating to police dispatch.");
        }
    }

    private void policeAlert() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate for police alert:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();

        int confirm = JOptionPane.showConfirmDialog(this,
            "CONFIRM POLICE DISPATCH\n\n"
            + "Vehicle : " + plate + "\n"
            + "Action  : Contact Police (112)\n\n"
            + "Are you sure?",
            "Police Dispatch", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm != JOptionPane.YES_OPTION) return;

        security.escalateToPolice(plate);
        String ref = "INC-" + System.currentTimeMillis();
        aLog("> POLICE DISPATCH: " + plate + " | Ref: " + ref);
        info("Police Alert Dispatched!\n\n"
           + "Vehicle : " + plate + "\n"
           + "Police  : 112\n"
           + "Ref     : " + ref + "\n\n"
           + "Officers have been notified.");
    }

    private void aLog(String msg) {
        adminLogArea.append(ts() + msg + "\n");
        adminLogArea.setCaretPosition(adminLogArea.getDocument().getLength());
    }

    // ════════════════════════════════════════════════════════════════════
    //  UI FACTORY HELPERS
    // ════════════════════════════════════════════════════════════════════
    private JPanel centreWrapper() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(BG); return p;
    }

    private JPanel floatingCard(int w, int h) {
        JPanel p = new JPanel();
        p.setBackground(CARD);
        p.setPreferredSize(new Dimension(w, h));
        p.setMaximumSize(new Dimension(w, h));
        p.setBorder(new CompoundBorder(
            new LineBorder(new Color(0xE2E8F0), 1, true),
            new EmptyBorder(2,2,2,2)));
        return p;
    }

    private JPanel topBar(String title) {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(RED);
        bar.setPreferredSize(new Dimension(0, 52));
        bar.setBorder(new EmptyBorder(0, 16, 0, 16));
        bar.add(label(title, HEADING_FONT, Color.WHITE), BorderLayout.CENTER);
        return bar;
    }

    private JPanel sidebar() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(CARD);
        p.setPreferredSize(new Dimension(210, 0));
        p.setBorder(new CompoundBorder(
            new MatteBorder(0,0,0,1, new Color(0xE2E8F0)),
            new EmptyBorder(20,14,20,14)));
        return p;
    }

    private JButton redBtn(String t) {
        JButton b = new JButton(t);
        b.setFont(new Font("SansSerif", Font.BOLD, 13));
        b.setBackground(RED); b.setForeground(Color.WHITE);
        b.setFocusPainted(false); b.setBorderPainted(false); b.setOpaque(true);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setAlignmentX(CENTER_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(RED_DARK); }
            public void mouseExited(MouseEvent e)  { b.setBackground(RED); }
        });
        return b;
    }

    private JButton ghostBtn(String t) {
        JButton b = new JButton(t);
        b.setFont(SMALL_FONT); b.setForeground(Color.WHITE);
        b.setBackground(new Color(0xB71C1C));
        b.setFocusPainted(false); b.setBorderPainted(false); b.setOpaque(true);
        b.setBorder(new EmptyBorder(6,12,6,12));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    private JButton linkBtn(String t) {
        JButton b = new JButton(t);
        b.setFont(SMALL_FONT); b.setForeground(RED);
        b.setBackground(CARD); b.setFocusPainted(false); b.setBorderPainted(false); b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setAlignmentX(CENTER_ALIGNMENT); return b;
    }

    private JButton sideBtn(String t) {
        JButton b = new JButton(t);
        b.setFont(BODY_FONT); b.setForeground(TEXT); b.setBackground(BG);
        b.setFocusPainted(false);
        b.setBorder(new CompoundBorder(
            new LineBorder(new Color(0xE2E8F0), 1, true),
            new EmptyBorder(7,10,7,10)));
        b.setOpaque(true); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(RED_LIGHT); }
            public void mouseExited(MouseEvent e)  { b.setBackground(BG); }
        });
        return b;
    }

    private JTextField inputField(String ph) {
        JTextField f = new JTextField(ph);
        f.setFont(BODY_FONT); f.setForeground(MUTED);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        f.setPreferredSize(new Dimension(300, 38));
        f.setBorder(new CompoundBorder(
            new LineBorder(new Color(0xCBD5E1), 1, true), new EmptyBorder(4,10,4,10)));
        f.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                if (f.getText().equals(ph)) { f.setText(""); f.setForeground(TEXT); }
                f.setBorder(new CompoundBorder(new LineBorder(RED,2,true), new EmptyBorder(4,10,4,10)));
            }
            public void focusLost(FocusEvent e) {
                if (f.getText().isEmpty()) { f.setText(ph); f.setForeground(MUTED); }
                f.setBorder(new CompoundBorder(new LineBorder(new Color(0xCBD5E1),1,true), new EmptyBorder(4,10,4,10)));
            }
        });
        return f;
    }

    private JPasswordField passField(String ph) {
        JPasswordField f = new JPasswordField(ph);
        f.setFont(BODY_FONT); f.setForeground(MUTED); f.setEchoChar((char)0);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        f.setPreferredSize(new Dimension(300, 38));
        f.setBorder(new CompoundBorder(
            new LineBorder(new Color(0xCBD5E1),1,true), new EmptyBorder(4,10,4,10)));
        f.addFocusListener(new FocusAdapter() {
            public void focusGained(FocusEvent e) {
                if (String.valueOf(f.getPassword()).equals(ph)) { f.setText(""); f.setForeground(TEXT); f.setEchoChar('●'); }
                f.setBorder(new CompoundBorder(new LineBorder(RED,2,true), new EmptyBorder(4,10,4,10)));
            }
            public void focusLost(FocusEvent e) {
                if (f.getPassword().length==0) { f.setText(ph); f.setForeground(MUTED); f.setEchoChar((char)0); }
                f.setBorder(new CompoundBorder(new LineBorder(new Color(0xCBD5E1),1,true), new EmptyBorder(4,10,4,10)));
            }
        });
        return f;
    }

    private JTable styledTable(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setFont(BODY_FONT); t.setRowHeight(30); t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0,0));
        t.setSelectionBackground(RED_LIGHT);
        t.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 11));
        t.getTableHeader().setBackground(new Color(0xF1F5F9));
        t.getTableHeader().setForeground(MUTED);
        t.getTableHeader().setBorder(new MatteBorder(0,0,1,0, new Color(0xE2E8F0)));
        return t;
    }

    private JTextArea logArea() {
        JTextArea ta = new JTextArea();
        ta.setFont(MONO_FONT); ta.setEditable(false);
        ta.setBackground(new Color(0x0F172A)); ta.setForeground(new Color(0x94A3B8));
        ta.setBorder(new EmptyBorder(8,8,8,8));
        return ta;
    }

    private JLabel label(String t, Font f, Color c) {
        JLabel l = new JLabel(t); l.setFont(f); l.setForeground(c); return l;
    }
    private JLabel centreLabel(String t, Font f, Color c) {
        JLabel l = label(t, f, c); l.setAlignmentX(CENTER_ALIGNMENT); return l;
    }
    private JLabel fieldLabel(String t) {
        return label(t, new Font("SansSerif", Font.BOLD, 11), MUTED);
    }
    private JLabel sectionLbl(String t) {
        JLabel l = label(t, new Font("SansSerif", Font.BOLD, 10), new Color(0x94A3B8));
        l.setAlignmentX(LEFT_ALIGNMENT); return l;
    }

    private Border titledBorder(String t) {
        return new TitledBorder(new LineBorder(new Color(0xE2E8F0)), t,
            TitledBorder.LEFT, TitledBorder.TOP, SMALL_FONT, MUTED);
    }

    private String ts() {
        return "[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] ";
    }

    private void info(String msg)  { JOptionPane.showMessageDialog(this, msg, "ValetPulse", JOptionPane.INFORMATION_MESSAGE); }
    private void warn(String msg)  { JOptionPane.showMessageDialog(this, msg, "ValetPulse — Warning", JOptionPane.WARNING_MESSAGE); }
    private void error(String msg) { JOptionPane.showMessageDialog(this, msg, "ValetPulse — Error", JOptionPane.ERROR_MESSAGE); }

    // ════════════════════════════════════════════════════════════════════
    //  ENTRY POINT
    // ════════════════════════════════════════════════════════════════════
    public static void launch() {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new ValetPulseGUI().setVisible(true));
    }
}
