package ui;

import model.*;
import service.*;
import db.DatabaseManager;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ValetPulse Captain Application (Admin & Security Control Center)
 * Dedicated administration console for parking lot operators and security officers.
 * 
 * Features:
 *  - Real-Time Live Sync with Driver App.
 *  - Interactive Driver Profile Click Options (SMS, OTP 2-Step, Police 112, Force Erase).
 *  - Automatic session erase when driver leaves slot.
 */
public class ValetPulseCaptainGUI extends JFrame {

    private final AuthService        auth        = new AuthService();
    private final ParkingService     parking     = new ParkingService();
    private final ReservationService reservation = new ReservationService();
    private final BillingService     billing     = new BillingService();
    private final SecurityService    security    = new SecurityService();
    private final DatabaseManager    db          = new DatabaseManager();
    private final server.ValetPulseServer mobileServer = new server.ValetPulseServer(db);
    private ParkingSite              parkingSite;

    // High Contrast Theme Palette
    static final Color BG_DARK      = new Color(0x0F, 0x17, 0x2A); // Slate 900
    static final Color CARD_DARK    = new Color(0x1E, 0x29, 0x3B); // Slate 800
    static final Color HEADER_DARK  = new Color(0x02, 0x06, 0x17); // Slate 950
    static final Color ACCENT_RED   = new Color(0xD9, 0x04, 0x29); // Crimson Red
    static final Color ACCENT_RED_HOVER = new Color(0xEF, 0x23, 0x3C);
    static final Color ACCENT_GREEN = new Color(0x10, 0xB9, 0x81); // Emerald
    static final Color ACCENT_AMBER = new Color(0xF5, 0x9E, 0x0B); // Amber
    static final Color TEXT_WHITE   = new Color(0xFF, 0xFF, 0xFF);
    static final Color TEXT_MUTED   = new Color(0x94, 0xA3, 0xB8);
    static final Color BORDER_COLOR = new Color(0x33, 0x41, 0x55);

    static final Font TITLE_FONT = new Font("Segoe UI", Font.BOLD, 22);
    static final Font HEAD_FONT  = new Font("Segoe UI", Font.BOLD, 13);
    static final Font BODY_FONT  = new Font("Segoe UI", Font.PLAIN, 12);
    static final Font MONO_FONT  = new Font("Consolas", Font.BOLD, 12);

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private DefaultTableModel activeDriversModel;
    private JTable            activeDriversTable;
    private JTextArea         captainLogArea;
    private JLabel            activeCountLbl;
    private JLabel            revenueTotalLbl;
    private JLabel            siteDetailsLbl;

    public ValetPulseCaptainGUI() {
        super("ValetPulse Captain — Admin & Security Control Console");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1120, 720);
        setMinimumSize(new Dimension(920, 620));
        setLocationRelativeTo(null);

        parkingSite = db.loadParkingSite();
        if (parkingSite == null) parkingSite = runFirstLaunchSetup();
        initCaptainData();

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(BG_DARK);

        // Header Panel
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(HEADER_DARK);
        header.setPreferredSize(new Dimension(0, 66));
        header.setBorder(new EmptyBorder(10, 24, 10, 24));

        JLabel titleLbl = new JLabel("🛡 ValetPulse Captain Console" +
                (parkingSite == null ? "" : " — " + parkingSite.getName()));
        titleLbl.setFont(TITLE_FONT);
        titleLbl.setForeground(ACCENT_RED);

        JLabel tagLbl = new JLabel("Click Driver Profile for Options • Live Sync • Timed SMS • 2-Step OTP • Police 112");
        tagLbl.setFont(BODY_FONT);
        tagLbl.setForeground(TEXT_MUTED);

        JPanel titleGrp = new JPanel(new GridLayout(2, 1, 0, 2));
        titleGrp.setOpaque(false);
        titleGrp.add(titleLbl);
        titleGrp.add(tagLbl);

        header.add(titleGrp, BorderLayout.WEST);

        // Sidebar Navigation
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(CARD_DARK);
        side.setPreferredSize(new Dimension(240, 0));
        side.setBorder(new EmptyBorder(20, 16, 20, 16));

        activeCountLbl = new JLabel("Active Drivers: 0");
        activeCountLbl.setFont(new Font("Segoe UI", Font.BOLD, 15));
        activeCountLbl.setForeground(ACCENT_GREEN);
        activeCountLbl.setAlignmentX(LEFT_ALIGNMENT);

        revenueTotalLbl = new JLabel("Total Revenue: Rs. 0.00");
        revenueTotalLbl.setFont(HEAD_FONT);
        revenueTotalLbl.setForeground(TEXT_MUTED);
        revenueTotalLbl.setAlignmentX(LEFT_ALIGNMENT);

        siteDetailsLbl = new JLabel(parkingSite == null ? "Parking setup required"
                : "Captain: " + parkingSite.getAdminName() + " — " + parkingSite.getLocation());
        siteDetailsLbl.setFont(BODY_FONT);
        siteDetailsLbl.setForeground(TEXT_MUTED);
        siteDetailsLbl.setAlignmentX(LEFT_ALIGNMENT);

        side.add(activeCountLbl);
        side.add(Box.createVerticalStrut(4));
        side.add(revenueTotalLbl);
        side.add(Box.createVerticalStrut(10));
        side.add(siteDetailsLbl);
        side.add(Box.createVerticalStrut(24));

        String[] captainActs = {
            "⚙ Configure Parking",
            "🔄 Sync Live Drivers",
            "🌐 Mobile Cloud Gateway",
            "👥 User Registry & Reports",
            "💰 Revenue Dashboard",
            "📱 Send 2-Hr Timed SMS",
            "🔑 2-Step OTP Verification",
            "🚨 Police 112 Dispatch",
            "🧹 Erase Session (Force Leave)"
        };

        for (String a : captainActs) {
            JButton btn = buildPillButton(a);
            btn.addActionListener(e -> handleCaptainAction(a));
            side.add(btn);
            side.add(Box.createVerticalStrut(10));
        }
        side.add(Box.createVerticalGlue());

        // Center Data Table: Live Parked Drivers
        String[] cols = {"Plate #", "Driver", "Phone", "Slot #", "Check-In", "Discharge Limit", "Time Left", "Status"};
        activeDriversModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };

        activeDriversTable = new JTable(activeDriversModel);
        activeDriversTable.setFont(BODY_FONT);
        activeDriversTable.setRowHeight(36);
        activeDriversTable.setBackground(CARD_DARK);
        activeDriversTable.setForeground(TEXT_WHITE);
        activeDriversTable.setGridColor(BORDER_COLOR);
        activeDriversTable.setSelectionBackground(ACCENT_RED);
        activeDriversTable.setSelectionForeground(TEXT_WHITE);

        // Click / Double Click listener on driver profile row
        activeDriversTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = activeDriversTable.getSelectedRow();
                if (row >= 0) {
                    openDriverProfileOptionsModal(row);
                }
            }
        });

        // High contrast Custom Header Renderer
        JTableHeader tableHeader = activeDriversTable.getTableHeader();
        tableHeader.setFont(new Font("Segoe UI", Font.BOLD, 12));
        tableHeader.setPreferredSize(new Dimension(0, 38));
        tableHeader.setReorderingAllowed(false);
        tableHeader.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                l.setBackground(HEADER_DARK);
                l.setForeground(ACCENT_RED);
                l.setFont(new Font("Segoe UI", Font.BOLD, 12));
                l.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 1, BORDER_COLOR),
                    BorderFactory.createEmptyBorder(6, 10, 6, 10)
                ));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        });

        // Cell Renderer for Status Highlighting
        activeDriversTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                l.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
                String status = String.valueOf(t.getValueAt(r, 7));

                if (status.contains("VERIFIED")) {
                    l.setBackground(new Color(0x06, 0x4E, 0x3B)); // Emerald 900
                    l.setForeground(new Color(0x34, 0xD3, 0x99)); // Emerald 400
                } else if (status.contains("OTP")) {
                    l.setBackground(new Color(0x1E, 0x3A, 0x8A)); // Blue 900
                    l.setForeground(new Color(0x93, 0xC5, 0xFD)); // Blue 300
                } else if (status.contains("OVERSTAY")) {
                    l.setBackground(new Color(0x99, 0x1B, 0x1B)); // Red 800
                    l.setForeground(TEXT_WHITE);
                } else if (status.contains("WARNING")) {
                    l.setBackground(new Color(0x92, 0x40, 0x0E)); // Amber 800
                    l.setForeground(TEXT_WHITE);
                } else {
                    l.setBackground(r % 2 == 0 ? CARD_DARK : BG_DARK);
                    l.setForeground(TEXT_WHITE);
                }

                if (sel) {
                    l.setBackground(ACCENT_RED);
                    l.setForeground(TEXT_WHITE);
                }
                return l;
            }
        });

        JScrollPane tableScroll = new JScrollPane(activeDriversTable);
        tableScroll.setBorder(BorderFactory.createLineBorder(BORDER_COLOR, 1));
        tableScroll.getViewport().setBackground(BG_DARK);

        // Bottom Log Console Area
        captainLogArea = new JTextArea();
        captainLogArea.setFont(MONO_FONT);
        captainLogArea.setEditable(false);
        captainLogArea.setBackground(HEADER_DARK);
        captainLogArea.setForeground(new Color(0x38, 0xBD, 0xF8)); // Sky Blue 400
        captainLogArea.setCaretColor(TEXT_WHITE);
        captainLogArea.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JScrollPane logScroll = new JScrollPane(captainLogArea);
        logScroll.setPreferredSize(new Dimension(0, 180));
        logScroll.setBorder(BorderFactory.createTitledBorder(
            BorderFactory.createLineBorder(BORDER_COLOR, 1),
            " Captain Real-Time Dispatch Log ",
            TitledBorder.LEFT, TitledBorder.TOP, HEAD_FONT, ACCENT_RED
        ));
        logScroll.getViewport().setBackground(HEADER_DARK);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, logScroll);
        split.setDividerLocation(340);
        split.setDividerSize(6);
        split.setBorder(new EmptyBorder(14, 14, 14, 14));
        split.setBackground(BG_DARK);

        root.add(header, BorderLayout.NORTH);
        root.add(side, BorderLayout.WEST);
        root.add(split, BorderLayout.CENTER);

        setContentPane(root);
        refreshLiveDriversTable();

        // 3-Second Auto Refresh & Live Sync Timer
        javax.swing.Timer timer = new javax.swing.Timer(3000, e -> refreshLiveDriversTable());
        timer.start();

        cLog("ValetPulse Captain Console ready. Real-time Live Sync active (3s intervals).");

        // Auto-start Mobile Cloud Server on port 8080
        new Thread(() -> {
            boolean ok = mobileServer.start(8080);
            if (ok) {
                cLog("🌐 Mobile Cloud Gateway active: http://" + server.ValetPulseServer.getLocalIpAddress() + ":8080");
            }
        }).start();
    }

    private void initCaptainData() {
        var users = db.loadUsers();
        if (!users.isEmpty()) auth.setUserStore(users);
        var bills = db.loadBills();
        bills.forEach(billing::addBill);

        if (parkingSite != null) {
            parking.configureSite(parkingSite);
            parking.restoreParkingSessions(db.loadParkingSessions());
        }
    }

    /**
     * Reads currently occupied slots.
     * Re-loads user data from disk so ANY driver login or slot booking in Driver App
     * instantly appears on Captain App screen!
     */
    private void refreshLiveDriversTable() {
        ParkingSite storedSite = db.loadParkingSite();
        if (storedSite != null && (parkingSite == null || !storedSite.toString().equals(parkingSite.toString()))) {
            parkingSite = storedSite;
            parking.configureSite(parkingSite);
            if (siteDetailsLbl != null) {
                siteDetailsLbl.setText("Captain: " + parkingSite.getAdminName() + " — " + parkingSite.getLocation());
            }
        }
        var loadedUsers = db.loadUsers();
        if (!loadedUsers.isEmpty()) auth.setUserStore(loadedUsers);
        billing.setBills(db.loadBills());
        parking.restoreParkingSessions(db.loadParkingSessions());

        activeDriversModel.setRowCount(0);
        int activeCount = 0;
        LocalDateTime now = LocalDateTime.now();

        for (ParkingLot lot : parking.getLots()) {
            for (ParkingSpace s : lot.getSpaces()) {
                if (!s.isFree() && s.getOccupiedByPlate() != null) {
                    activeCount++;
                    String plate = s.getOccupiedByPlate();

                    User u = findUserByPlate(plate);
                    String driverName = u != null ? u.getUsername() : "Guest Driver";
                    String phone      = u != null ? u.getPhoneNumber() : "+91-9876543210";

                    LocalDateTime checkIn = s.getOccupiedSince() != null ? s.getOccupiedSince() : now;
                    LocalDateTime limit   = checkIn.plusHours(2);
                    long minsLeft = java.time.Duration.between(now, limit).toMinutes();

                    DatabaseManager.OtpChallenge otpStat = db.getOtpForPlate(plate);
                    String statusStr;
                    if (otpStat != null && "VERIFIED".equalsIgnoreCase(otpStat.getStatus())) {
                        statusStr = "✅ VERIFIED SAFE";
                    } else if (otpStat != null && "PENDING".equalsIgnoreCase(otpStat.getStatus())) {
                        statusStr = "🔑 AWAITING OTP MATCH";
                    } else if (minsLeft <= 0) {
                        statusStr = "⚠️ OVERSTAY EXCEEDED";
                    } else if (minsLeft <= 15) {
                        statusStr = "⏳ SMS WARNING SENT";
                    } else {
                        statusStr = "OK (PARKED)";
                    }

                    activeDriversModel.addRow(new Object[]{
                        plate, driverName, phone, "Slot #" + s.getId(),
                        checkIn.format(FMT), limit.format(FMT),
                        minsLeft <= 0 ? "+" + Math.abs(minsLeft) + " min over" : minsLeft + " mins left",
                        statusStr
                    });
                }
            }
        }

        activeCountLbl.setText("Active Drivers: " + activeCount);
        revenueTotalLbl.setText("Total Revenue: Rs. " + String.format("%.2f", billing.getTotalRevenue()));
    }

    /**
     * Opens Interactive Action Options Modal when Captain clicks a driver's row/profile.
     */
    private void openDriverProfileOptionsModal(int row) {
        String plate  = (String) activeDriversModel.getValueAt(row, 0);
        String driver = (String) activeDriversModel.getValueAt(row, 1);
        String phone  = (String) activeDriversModel.getValueAt(row, 2);
        String slot   = (String) activeDriversModel.getValueAt(row, 3);
        String left   = (String) activeDriversModel.getValueAt(row, 6);
        String status = (String) activeDriversModel.getValueAt(row, 7);

        String[] options = {
            "📱 Send Departure Warning SMS",
            "🔑 Initiate 2-Step OTP Verification",
            "📄 Share Driver Visit Report",
            "🚨 Dispatch Police (112)",
            "📞 View Contact Info",
            "🧹 Force Discharge & Erase Session",
            "Cancel"
        };

        cLog("Captain clicked profile for Driver: " + driver + " (" + plate + ")");

        int choice = JOptionPane.showOptionDialog(
            this,
            "👤 DRIVER PROFILE & SECURITY ACTIONS\n\n"
            + "Driver Name     : " + driver + "\n"
            + "Vehicle Plate   : " + plate + "\n"
            + "Emergency Phone : " + phone + "\n"
            + "Parked Slot     : " + slot + "\n"
            + "Time Remaining  : " + left + "\n"
            + "Security Status : " + status + "\n\n"
            + "Select security or communication action to execute:",
            "ValetPulse Captain — Driver Options (" + driver + ")",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            options,
            options[0]
        );

        if (choice == 0) {
            sendDepartureSMSForDriver(driver, plate, phone, slot, left);
        } else if (choice == 1) {
            initiateOTPVerificationForPlate(plate, phone);
        } else if (choice == 2) {
            shareDriverVisitReport(driver, plate, phone);
        } else if (choice == 3) {
            dispatchPolice112ForPlate(plate);
        } else if (choice == 4) {
            JOptionPane.showMessageDialog(this,
                "📞 Driver Contact Info:\n\n"
                + "Driver   : " + driver + "\n"
                + "Plate    : " + plate + "\n"
                + "Phone    : " + phone + "\n"
                + "Status   : " + status,
                "Contact Details", JOptionPane.INFORMATION_MESSAGE);
        } else if (choice == 5) {
            forceEraseSessionForPlate(plate);
        }
    }

    private void shareDriverVisitReport(String driver, String plate, String phone) {
        cLog("Generating visit history report for " + driver + " (" + plate + ")...");
        java.util.List<Bill> allBills = db.loadBills();
        java.util.List<Bill> userBills = new ArrayList<>();
        double totalSpent = 0;
        for (Bill b : allBills) {
            if (plate.equalsIgnoreCase(b.getPlateNumber())) {
                userBills.add(b);
                totalSpent += b.getTotalAmount();
            }
        }

        StringBuilder sb = new StringBuilder();
        sb.append("📋 DRIVER VISIT & BILLING HISTORY REPORT\n");
        sb.append("=========================================\n");
        sb.append("Driver Name     : ").append(driver).append("\n");
        sb.append("Vehicle Plate   : ").append(plate).append("\n");
        sb.append("Contact Phone   : ").append(phone).append("\n");
        sb.append("Total Visits    : ").append(userBills.size()).append("\n");
        sb.append("Total Amount    : Rs. ").append(String.format("%.2f", totalSpent)).append("\n\n");
        sb.append("Recent Invoices:\n");
        for (Bill b : userBills) {
            sb.append(String.format("  • BILL-%04d | Rs. %.2f | %s | %s%n",
                    b.getBillId(), b.getTotalAmount(), b.getPaymentStatus(), b.getPaymentMethod()));
        }

        int opt = JOptionPane.showOptionDialog(this,
                sb.toString(),
                "Driver Report — " + driver,
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                new String[]{"👥 Open Full Registry", "📋 Copy Text", "Close"},
                "👥 Open Full Registry");

        if (opt == 0) {
            openUserReportDialog();
        } else if (opt == 1) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(sb.toString()), null);
            JOptionPane.showMessageDialog(this, "Copied driver report to clipboard!", "Copied", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private User findUserByPlate(String plate) {
        for (User u : auth.getUserStore().values()) {
            if (plate.equalsIgnoreCase(u.getVehiclePlate())) return u;
        }
        return null;
    }

    private void handleCaptainAction(String action) {
        if (action.startsWith("⚙")) {
            configureParkingSite();

        } else if (action.startsWith("🔄")) {
            refreshLiveDriversTable();
            cLog("Live sync executed. Active sessions updated.");

        } else if (action.startsWith("🌐")) {
            openMobileServerModal();

        } else if (action.startsWith("👥")) {
            openUserReportDialog();

        } else if (action.startsWith("💰") || action.startsWith("📊")) {
            openRevenueAnalyticsDialog();

        } else if (action.startsWith("📱")) {
            sendDepartureSMS();

        } else if (action.startsWith("🔑")) {
            initiateOTPVerification();

        } else if (action.startsWith("🚨")) {
            dispatchPolice112();

        } else if (action.startsWith("🧹")) {
            forceEraseSession();
        }
    }

    private void openMobileServerModal() {
        if (!mobileServer.isRunning()) {
            mobileServer.start(8080);
        }
        String localIp = server.ValetPulseServer.getLocalIpAddress();
        String localUrl = "http://" + localIp + ":8080/";

        String msg = "🌐 VALETPULSE MOBILE CLOUD GATEWAY\n\n"
                + "Status: 🟢 ACTIVE & LISTENING on Port 8080\n\n"
                + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n"
                + "📱 OPTION 1: LOCAL WI-FI / HOTSPOT ACCESS\n"
                + "If your phone is on the same Wi-Fi / Laptop Hotspot:\n"
                + "Open this URL in Chrome or Safari on your phone:\n"
                + "👉 " + localUrl + "\n\n"
                + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n"
                + "🌍 OPTION 2: PUBLIC CLOUD ACCESS (Via 4G / 5G Mobile Data)\n"
                + "If your phone is on Mobile Data (4G/5G):\n"
                + "1. Double-click START_PUBLIC_CLOUD_TUNNEL.bat on this PC\n"
                + "   (or run: ssh -R 80:localhost:8080 nokey@localhost.run)\n"
                + "2. Open the generated HTTPS link on your smartphone!\n\n"
                + "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n"
                + "📲 INSTALL AS MOBILE APP ON PHONE:\n"
                + "• Android: Tap 'Install App' banner or Chrome 3-dots -> 'Add to Home screen'\n"
                + "• iPhone : Tap Safari Share button -> 'Add to Home Screen'\n\n"
                + "Any booking or payment on your phone will sync live to this screen!";

        int opt = JOptionPane.showOptionDialog(
                this,
                msg,
                "ValetPulse Mobile Cloud Gateway",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.INFORMATION_MESSAGE,
                null,
                new String[]{"📋 Copy Mobile URL", "🌐 Open on PC", "Close"},
                "📋 Copy Mobile URL"
        );

        if (opt == 0) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(localUrl), null);
            JOptionPane.showMessageDialog(this, "Copied " + localUrl + " to clipboard!", "Copied", JOptionPane.INFORMATION_MESSAGE);
        } else if (opt == 1) {
            if (Desktop.isDesktopSupported()) {
                try {
                    Desktop.getDesktop().browse(new java.net.URI("http://localhost:8080/"));
                } catch (Exception ignored) {}
            }
        }
    }

    private void openUserReportDialog() {
        cLog("Opening User Registry & Driver Reports dialog...");
        UserReportDialog dlg = new UserReportDialog(this, db, parkingSite);
        dlg.setVisible(true);
    }

    private void openRevenueAnalyticsDialog() {
        cLog("Opening Revenue Analytics & Financial Audit Ledger...");
        RevenueAnalyticsDialog dlg = new RevenueAnalyticsDialog(this, db, parkingSite);
        dlg.setVisible(true);
    }

    /** First launch asks the mall/complex administrator to define its parking station. */
    private ParkingSite runFirstLaunchSetup() {
        JOptionPane.showMessageDialog(this,
                "Welcome to ValetPulse Captain.\n\nSet up this mall or parking complex before drivers can allocate slots.",
                "First-time Captain setup", JOptionPane.INFORMATION_MESSAGE);
        return collectParkingSite();
    }

    private void configureParkingSite() {
        if (!parking.getLots().isEmpty()) {
            for (ParkingLot lot : parking.getLots()) {
                for (ParkingSpace space : lot.getSpaces()) {
                    if (!space.isFree()) {
                        JOptionPane.showMessageDialog(this,
                                "Finish or clear all active sessions before changing parking capacity.",
                                "Parking configuration", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                }
            }
        }
        ParkingSite replacement = collectParkingSite();
        if (replacement == null) return;
        parkingSite = replacement;
        db.saveParkingSite(parkingSite);
        parking.configureSite(parkingSite);
        db.saveParkingSessions(parking.getLots());
        siteDetailsLbl.setText("Captain: " + parkingSite.getAdminName() + " — " + parkingSite.getLocation());
        refreshLiveDriversTable();
        cLog("Parking profile saved: " + parkingSite + " | Cars: " + parkingSite.getCarSlots()
                + " | Bikes: " + parkingSite.getBikeSlots());
    }

    private ParkingSite collectParkingSite() {
        String name = requiredInput("Mall / parking complex name:");
        String location = requiredInput("Location or address:");
        String adminName = requiredInput("Captain / admin name:");
        String adminPhone = requiredInput("Captain / admin phone:");
        Integer carSlots = slotCount("Number of CAR slots:");
        Integer bikeSlots = slotCount("Number of BIKE slots:");
        if (name == null || location == null || adminName == null || adminPhone == null
                || carSlots == null || bikeSlots == null || carSlots + bikeSlots == 0) {
            JOptionPane.showMessageDialog(this, "Setup was not saved. Enter at least one parking slot.",
                    "Parking setup", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        if (name.contains("|") || location.contains("|") || adminName.contains("|") || adminPhone.contains("|")) {
            JOptionPane.showMessageDialog(this, "The | character is not allowed in setup fields.",
                    "Parking setup", JOptionPane.WARNING_MESSAGE);
            return null;
        }
        return new ParkingSite(name, location, adminName, adminPhone, carSlots, bikeSlots);
    }

    private String requiredInput(String prompt) {
        String value = JOptionPane.showInputDialog(this, prompt);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Integer slotCount(String prompt) {
        String value = JOptionPane.showInputDialog(this, prompt, "0");
        if (value == null) return null;
        try {
            int count = Integer.parseInt(value.trim());
            return count >= 0 ? count : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void sendDepartureSMSForDriver(String driver, String plate, String phone, String slot, String left) {
        cLog("📱 SMS Sent to " + driver + " (" + phone + ") for " + plate);
        JOptionPane.showMessageDialog(this,
            "📱 SMS Warning Dispatched!\n\n"
            + "Recipient : " + driver + " (" + phone + ")\n"
            + "Vehicle   : " + plate + "\n"
            + "Slot      : " + slot + "\n\n"
            + "Message Content:\n"
            + "'ValetPulse Alert: Vehicle " + plate + " in " + slot + " has " + left + ". Please discharge or extend slot duration.'",
            "SMS Warning Dispatched", JOptionPane.INFORMATION_MESSAGE);
    }

    private void sendDepartureSMS() {
        int rows = activeDriversModel.getRowCount();
        if (rows == 0) {
            JOptionPane.showMessageDialog(this, "No active drivers parked right now.", "ValetPulse Captain", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        StringBuilder log = new StringBuilder();
        for (int i = 0; i < rows; i++) {
            String plate = (String) activeDriversModel.getValueAt(i, 0);
            String driver = (String) activeDriversModel.getValueAt(i, 1);
            String phone  = (String) activeDriversModel.getValueAt(i, 2);
            String slot   = (String) activeDriversModel.getValueAt(i, 3);
            String left   = (String) activeDriversModel.getValueAt(i, 6);

            log.append("📱 SMS Sent to ").append(driver).append(" (").append(phone).append("):\n")
               .append("   'ValetPulse Alert: Vehicle ").append(plate).append(" in ").append(slot)
               .append(" has ").append(left).append(". Please discharge or extend.'\n\n");
        }

        cLog("Automated SMS Warnings Dispatched to " + rows + " active driver(s).");
        JOptionPane.showMessageDialog(this, log.toString(), "Automated SMS Warning System", JOptionPane.INFORMATION_MESSAGE);
    }

    private void initiateOTPVerificationForPlate(String plate, String phone) {
        User u = findUserByPlate(plate);
        String driverName = u != null ? u.getUsername() : "Driver (" + plate + ")";

        DatabaseManager.OtpChallenge existing = db.getPendingOtpForPlate(plate);
        if (existing == null) {
            String otp = String.valueOf(100000 + new Random().nextInt(900000));
            db.saveOtpChallenge(plate, driverName, otp);
            cLog("🔑 2-Step Verification OTP dispatched to driver " + driverName + " (" + plate + "). Code sent to driver's account alone.");
        } else {
            cLog("🔑 Existing pending OTP challenge active for driver " + driverName + " (" + plate + ").");
        }

        // Inform Captain that the OTP is visible ONLY on the driver's screen
        String infoMsg = "🔑 2-STEP VERIFICATION CHALLENGE DISPATCHED\n\n"
                + "Target Vehicle : " + plate + "\n"
                + "Driver Account : " + driverName + " (" + phone + ")\n\n"
                + "🔒 The 6-digit verification code has been dispatched to this driver's account ALONE.\n"
                + "It is visible ONLY on the logged-in driver's screen.\n\n"
                + "Ask the driver to read out or show the verification number from their phone/screen.";

        JOptionPane.showMessageDialog(this, infoMsg, "OTP Sent to Driver's Account", JOptionPane.INFORMATION_MESSAGE);

        // Prompt Captain to enter the OTP received from driver
        String inputOtp = JOptionPane.showInputDialog(this, 
                "Enter the 6-digit verification OTP received from driver " + driverName + " (" + plate + "):",
                "Verify Driver Code", JOptionPane.QUESTION_MESSAGE);

        if (inputOtp == null || inputOtp.isBlank()) {
            cLog("Verification paused for " + plate + ". OTP challenge remains active on driver's screen.");
            refreshLiveDriversTable();
            return;
        }

        boolean matches = db.verifyOtp(plate, inputOtp.trim());
        if (matches) {
            cLog("✅ 2-Step Verification PASSED for " + plate + ". Driver identity confirmed.");
            JOptionPane.showMessageDialog(this,
                    "✅ 2-STEP VERIFICATION PASSED!\n\n"
                    + "The OTP entered matches the code received by the driver.\n"
                    + "Driver " + driverName + " (" + plate + ") identity is CONFIRMED SAFE.",
                    "Verification Successful", JOptionPane.INFORMATION_MESSAGE);
        } else {
            cLog("❌ 2-Step Verification FAILED for " + plate + ". Incorrect OTP entered.");
            JOptionPane.showMessageDialog(this,
                    "❌ VERIFICATION FAILED!\n\n"
                    + "The OTP you entered does NOT match the code sent to the driver's screen.\n"
                    + "Security alert remains active for vehicle " + plate + ".",
                    "Verification Failed", JOptionPane.ERROR_MESSAGE);
        }
        refreshLiveDriversTable();
    }

    private void initiateOTPVerification() {
        int rows = activeDriversModel.getRowCount();
        String plate = null;
        if (rows > 0) {
            String[] plates = new String[rows];
            for (int i = 0; i < rows; i++) {
                plates[i] = (String) activeDriversModel.getValueAt(i, 0) + " (" + activeDriversModel.getValueAt(i, 1) + ")";
            }
            int choice = JOptionPane.showOptionDialog(this,
                    "Select driver to send 2-Step Verification OTP:",
                    "2-Step OTP Verification",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, plates, plates[0]);
            if (choice >= 0 && choice < rows) {
                plate = (String) activeDriversModel.getValueAt(choice, 0);
            }
        }
        if (plate == null) {
            plate = JOptionPane.showInputDialog(this, "Enter vehicle plate for 2-Step OTP challenge:");
        }
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();

        User u = findUserByPlate(plate);
        String phone = u != null ? u.getPhoneNumber() : "+91-9876543210";
        initiateOTPVerificationForPlate(plate, phone);
    }

    private void dispatchPolice112ForPlate(String plate) {
        int confirm = JOptionPane.showConfirmDialog(this,
            "🚨 CONFIRM EMERGENCY POLICE 112 DISPATCH\n\n"
            + "Target Vehicle : " + plate + "\n"
            + "Action         : Alert Local Police Hotline (112)\n\n"
            + "Are you sure you want to trigger emergency dispatch?",
            "Police Emergency Dispatch", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) return;

        String refNo = "POLICE-REF-" + (100000 + new Random().nextInt(900000));
        cLog("🚨 EMERGENCY DISPATCH: Police 112 Hotline alerted for vehicle " + plate + " | Ref: " + refNo);

        JOptionPane.showMessageDialog(this,
            "🚨 POLICE 112 HOTLINE DISPATCHED!\n\n"
            + "Target Vehicle : " + plate + "\n"
            + "Hotline        : 112 Emergency Control Room\n"
            + "Incident Ref   : " + refNo + "\n\n"
            + "Automated location payload sent to local patrol unit.",
            "Police Alert Sent", JOptionPane.ERROR_MESSAGE);
    }

    private void dispatchPolice112() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate for Emergency Police 112 Dispatch:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();
        dispatchPolice112ForPlate(plate);
    }

    private void forceEraseSessionForPlate(String plate) {
        parking.restoreParkingSessions(db.loadParkingSessions());
        Bill bill = parking.checkout(plate);
        if (bill != null) {
            db.saveParkingSessions(parking.getLots());
            cLog("🧹 Active session for vehicle " + plate + " ERASED. Slot #" + bill.getSpaceId() + " released.");
            refreshLiveDriversTable();
            JOptionPane.showMessageDialog(this, "Active tracking info for " + plate + " erased.\nSlot #" + bill.getSpaceId() + " is now FREE.", "Session Erased", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, "No active session found for plate " + plate, "Notice", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void forceEraseSession() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate to manual clear/erase session:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();
        forceEraseSessionForPlate(plate);
    }

    private void exportRevenueReport() {
        openRevenueAnalyticsDialog();
    }

    private JButton buildPillButton(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                boolean isHover = getModel().isRollover();
                boolean isPressed = getModel().isPressed();

                if (isPressed) {
                    g2.setColor(new Color(0x99, 0x03, 0x1D));
                } else if (isHover) {
                    g2.setColor(ACCENT_RED_HOVER);
                } else {
                    g2.setColor(ACCENT_RED);
                }

                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();

                super.paintComponent(g);
            }
        };

        b.setFont(HEAD_FONT);
        b.setForeground(TEXT_WHITE);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        b.setPreferredSize(new Dimension(210, 40));
        return b;
    }

    private void cLog(String msg) {
        captainLogArea.append("[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + msg + "\n");
        captainLogArea.setCaretPosition(captainLogArea.getDocument().getLength());
    }

    public static void launch() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new ValetPulseCaptainGUI().setVisible(true));
    }
}
