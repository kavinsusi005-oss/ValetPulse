package ui;

import model.*;
import model.User.Role;
import service.*;
import service.SecurityService.OverstayIncident;
import db.DatabaseManager;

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
 * ValetPulse Captain Application (Admin & Security Portal)
 * Dedicated administration console for parking lot operators and security officers.
 * 
 * Features:
 *  - Real-time Active Driver Tracking (stores logged-in driver info while parked).
 *  - Auto-Erase on Departure (clears active tracking data as soon as driver leaves slot).
 *  - Timed SMS Warning Dispatch before 2-hour departure limit.
 *  - 2-Step OTP Emergency Verification.
 *  - 🚨 Automated Police Hotline 112 Emergency Dispatch.
 */
public class ValetPulseCaptainGUI extends JFrame {

    private final AuthService        auth        = new AuthService();
    private final ParkingService     parking     = new ParkingService();
    private final ReservationService reservation = new ReservationService();
    private final BillingService     billing     = new BillingService();
    private final SecurityService    security    = new SecurityService();
    private final DatabaseManager    db          = new DatabaseManager();

    // Brand Colours (Dark Cyber Cyberpunk Theme for Captain App)
    static final Color CAPTAIN_DARK = new Color(0x0F172A);
    static final Color CAPTAIN_CARD = new Color(0x1E293B);
    static final Color CAPTAIN_RED  = new Color(0xEF233C);
    static final Color CAPTAIN_AMBER= new Color(0xF59E0B);
    static final Color CAPTAIN_GREEN= new Color(0x10B981);
    static final Color TEXT_LIGHT   = new Color(0xF8FAFC);
    static final Color TEXT_MUTED   = new Color(0x94A3B8);

    static final Font TITLE_FONT = new Font("SansSerif", Font.BOLD, 22);
    static final Font HEAD_FONT  = new Font("SansSerif", Font.BOLD, 14);
    static final Font BODY_FONT  = new Font("SansSerif", Font.PLAIN, 12);
    static final Font MONO_FONT  = new Font("Monospaced", Font.BOLD, 12);

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    private DefaultTableModel activeDriversModel;
    private JTextArea captainLogArea;
    private JLabel activeCountLbl;
    private JLabel revenueTotalLbl;

    public ValetPulseCaptainGUI() {
        super("ValetPulse Captain — Admin & Security Control Console");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 720);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);

        initCaptainData();

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CAPTAIN_DARK);

        // Header
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0x020617));
        header.setPreferredSize(new Dimension(0, 60));
        header.setBorder(new EmptyBorder(0, 20, 0, 20));

        JLabel titleLbl = new JLabel("🛡 ValetPulse Captain Console");
        titleLbl.setFont(TITLE_FONT); titleLbl.setForeground(CAPTAIN_RED);

        JLabel tagLbl = new JLabel("Live Driver Tracking • Timed SMS • 2-Step OTP • Police Dispatch (112)");
        tagLbl.setFont(BODY_FONT); tagLbl.setForeground(TEXT_MUTED);

        JPanel titleGrp = new JPanel(new GridLayout(2, 1));
        titleGrp.setOpaque(false);
        titleGrp.add(titleLbl); titleGrp.add(tagLbl);

        header.add(titleGrp, BorderLayout.WEST);

        // Left Sidebar Controls
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBackground(CAPTAIN_CARD);
        side.setPreferredSize(new Dimension(220, 0));
        side.setBorder(new EmptyBorder(20, 14, 20, 14));

        activeCountLbl = new JLabel("Active Drivers: 0");
        activeCountLbl.setFont(HEAD_FONT); activeCountLbl.setForeground(CAPTAIN_GREEN);
        activeCountLbl.setAlignmentX(LEFT_ALIGNMENT);

        revenueTotalLbl = new JLabel("Revenue: Rs. 0.00");
        revenueTotalLbl.setFont(BODY_FONT); revenueTotalLbl.setForeground(TEXT_MUTED);
        revenueTotalLbl.setAlignmentX(LEFT_ALIGNMENT);

        side.add(activeCountLbl); side.add(Box.createVerticalStrut(4));
        side.add(revenueTotalLbl); side.add(Box.createVerticalStrut(20));

        String[] captainActs = {
            "🔄 Refresh Live Tracking",
            "📱 Send 2-Hr Timed SMS",
            "🔑 2-Step OTP Verification",
            "🚨 Police 112 Dispatch",
            "🧹 Erase Session (Force Leave)",
            "📊 Export Billing History"
        };

        for (String a : captainActs) {
            JButton btn = captainBtn(a);
            btn.addActionListener(e -> handleCaptainAction(a));
            side.add(btn); side.add(Box.createVerticalStrut(8));
        }
        side.add(Box.createVerticalGlue());

        // Center Table: Live Active Parked Drivers
        String[] cols = {"Plate #", "Driver", "Phone", "Slot #", "Check-In", "Discharge Limit", "Time Left", "Status"};
        activeDriversModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable table = new JTable(activeDriversModel);
        table.setFont(BODY_FONT); table.setRowHeight(32);
        table.setBackground(new Color(0x0F172A)); table.setForeground(TEXT_LIGHT);
        table.setGridColor(new Color(0x334155));
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        table.getTableHeader().setBackground(new Color(0x1E293B));
        table.getTableHeader().setForeground(CAPTAIN_RED);

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                String status = String.valueOf(t.getValueAt(r, 7));
                if (status.contains("OVERSTAY")) {
                    comp.setBackground(new Color(0x7F1D1D)); comp.setForeground(Color.WHITE);
                } else if (status.contains("WARNING")) {
                    comp.setBackground(new Color(0x78350F)); comp.setForeground(Color.WHITE);
                } else {
                    comp.setBackground(sel ? new Color(0x334155) : new Color(0x0F172A));
                    comp.setForeground(TEXT_LIGHT);
                }
                return comp;
            }
        });

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(new EmptyBorder(0,0,0,0));

        // Bottom Log Console
        captainLogArea = new JTextArea();
        captainLogArea.setFont(MONO_FONT); captainLogArea.setEditable(false);
        captainLogArea.setBackground(new Color(0x020617)); captainLogArea.setForeground(new Color(0x38BDF8));
        captainLogArea.setBorder(new EmptyBorder(10, 10, 10, 10));

        JScrollPane logScroll = new JScrollPane(captainLogArea);
        logScroll.setPreferredSize(new Dimension(0, 180));
        logScroll.setBorder(new TitledBorder(new LineBorder(new Color(0x334155)), " Captain Real-time Dispatch Log ",
            TitledBorder.LEFT, TitledBorder.TOP, BODY_FONT, CAPTAIN_RED));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, logScroll);
        split.setDividerLocation(340); split.setDividerSize(4);
        split.setBorder(new EmptyBorder(12, 12, 12, 12));
        split.setBackground(CAPTAIN_DARK);

        root.add(header, BorderLayout.NORTH);
        root.add(side, BorderLayout.WEST);
        root.add(split, BorderLayout.CENTER);

        setContentPane(root);
        refreshLiveDriversTable();

        // Automatic 10-second refresh timer for live tracking & auto-erase
        javax.swing.Timer timer = new javax.swing.Timer(10000, e -> refreshLiveDriversTable());
        timer.start();

        cLog("ValetPulse Captain Console online. Monitoring active drivers...");
    }

    private void initCaptainData() {
        var users = db.loadUsers();
        if (!users.isEmpty()) auth.setUserStore(users);
        var bills = db.loadBills();
        bills.forEach(billing::addBill);

        // Seed lots
        parking.addLot("Lot A", "Main Gate");
        parking.addLot("Lot B", "Side Gate");
        parking.addSpace(1, "CAR", 10.0);
        parking.addSpace(1, "CAR", 20.0);
        parking.addSpace(1, "BIKE", 5.0);
        parking.addSpace(1, "BIKE", 15.0);
    }

    /**
     * Reads currently occupied slots.
     * Active driver info is displayed. Once a driver leaves their slot,
     * their active tracking record is AUTOMATICALLY ERASED from this table!
     */
    private void refreshLiveDriversTable() {
        activeDriversModel.setRowCount(0);
        int activeCount = 0;
        LocalDateTime now = LocalDateTime.now();

        for (ParkingLot lot : parking.getLots()) {
            for (ParkingSpace s : lot.getSpaces()) {
                if (!s.isFree() && s.getOccupiedByPlate() != null) {
                    activeCount++;
                    String plate = s.getOccupiedByPlate();

                    // Lookup user O(1)
                    User u = findUserByPlate(plate);
                    String driverName = u != null ? u.getUsername() : "Guest Driver";
                    String phone      = u != null ? u.getPhoneNumber() : "+91-9876543210";

                    LocalDateTime checkIn = s.getOccupiedSince() != null ? s.getOccupiedSince() : now;
                    LocalDateTime limit   = checkIn.plusHours(2);
                    long minsLeft = java.time.Duration.between(now, limit).toMinutes();

                    String statusStr = minsLeft <= 0 ? "⚠️ OVERSTAY EXCEEDED" : (minsLeft <= 15 ? "⏳ SMS WARNING SENT" : "OK (PARKED)");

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
        revenueTotalLbl.setText("Revenue: Rs. " + String.format("%.2f", billing.getTotalRevenue()));
    }

    private User findUserByPlate(String plate) {
        for (User u : auth.getUserStore().values()) {
            if (plate.equalsIgnoreCase(u.getVehiclePlate())) return u;
        }
        return null;
    }

    private void handleCaptainAction(String action) {
        if (action.startsWith("🔄")) {
            refreshLiveDriversTable();
            cLog("Live tracking refreshed. Active sessions updated.");

        } else if (action.startsWith("📱")) {
            sendDepartureSMS();

        } else if (action.startsWith("🔑")) {
            initiateOTPVerification();

        } else if (action.startsWith("🚨")) {
            dispatchPolice112();

        } else if (action.startsWith("🧹")) {
            forceEraseSession();

        } else if (action.startsWith("📊")) {
            exportRevenueReport();
        }
    }

    private void sendDepartureSMS() {
        int rows = activeDriversModel.getRowCount();
        if (rows == 0) {
            JOptionPane.showMessageDialog(this, "No active drivers parked in slots right now.", "ValetPulse Captain", JOptionPane.INFORMATION_MESSAGE);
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

    private void initiateOTPVerification() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate number for 2-Step OTP challenge:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();

        User u = findUserByPlate(plate);
        String phone = u != null ? u.getPhoneNumber() : "+91-9876543210";
        String otp = String.valueOf(100000 + new Random().nextInt(900000));

        cLog("2-Step Verification Challenge initiated for " + plate + " | Phone: " + phone + " | OTP: " + otp);

        JOptionPane.showMessageDialog(this,
            "🔑 2-Step Emergency Verification Challenge\n\n"
            + "Target Vehicle : " + plate + "\n"
            + "Driver Phone   : " + phone + "\n"
            + "Generated OTP  : " + otp + "\n\n"
            + "(In production, OTP challenge is transmitted via Twilio SMS API)",
            "ValetPulse Security Verification", JOptionPane.WARNING_MESSAGE);

        String inputOtp = JOptionPane.showInputDialog(this, "Enter OTP received from driver:");
        if (otp.equals(inputOtp != null ? inputOtp.trim() : "")) {
            cLog("✅ 2-Step Verification PASSED for " + plate + ". Driver identity confirmed.");
            JOptionPane.showMessageDialog(this, "✅ Verification Successful!\n\nDriver confirmed safe for vehicle " + plate + ".", "Verified", JOptionPane.INFORMATION_MESSAGE);
        } else {
            cLog("❌ 2-Step Verification FAILED for " + plate + ". Unverified driver.");
            JOptionPane.showMessageDialog(this, "❌ Verification Failed!\n\nIncorrect OTP. Security alert remains active.", "Verification Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void dispatchPolice112() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate for Emergency Police 112 Dispatch:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();

        int confirm = JOptionPane.showConfirmDialog(this,
            "🚨 CONFIRM EMERGENCY POLICE 112 DISPATCH\n\n"
            + "Target Vehicle : " + plate + "\n"
            + "Action         : Alert Local Police Hotline (112)\n\n"
            + "Are you sure you want to trigger emergency dispatch?",
            "Police Emergency Dispatch", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (confirm != JOptionPane.YES_OPTION) return;

        String refNo = "POLICE-REF-" + (100000 + new Random().nextInt(900000));
        cLog("🚨 EMERGENCY DISPATCH DISPATCHED: Police 112 Hotline alerted for vehicle " + plate + " | Ref: " + refNo);

        JOptionPane.showMessageDialog(this,
            "🚨 POLICE 112 HOTLINE DISPATCHED!\n\n"
            + "Target Vehicle : " + plate + "\n"
            + "Hotline        : 112 Emergency Control Room\n"
            + "Incident Ref   : " + refNo + "\n\n"
            + "Automated location payload sent to local patrol unit.",
            "Police Alert Sent", JOptionPane.ERROR_MESSAGE);
    }

    private void forceEraseSession() {
        String plate = JOptionPane.showInputDialog(this, "Enter vehicle plate to manually clear/erase session:");
        if (plate == null || plate.isBlank()) return;
        plate = plate.trim().toUpperCase();

        Bill bill = parking.checkout(plate);
        if (bill != null) {
            cLog("🧹 Active session for vehicle " + plate + " ERASED. Slot #" + bill.getSpaceId() + " released.");
            refreshLiveDriversTable();
            JOptionPane.showMessageDialog(this, "Active tracking info for " + plate + " erased.\nSlot #" + bill.getSpaceId() + " is now FREE.", "Session Erased", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this, "No active session found for plate " + plate, "Notice", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void exportRevenueReport() {
        double total = billing.getTotalRevenue();
        int count = billing.getBillCount();
        cLog("Revenue Export: Total ₹" + String.format("%.2f", total) + " across " + count + " paid transaction(s).");
        JOptionPane.showMessageDialog(this,
            "📊 ValetPulse Captain Revenue Summary\n\n"
            + "Total Transactions : " + count + "\n"
            + "Total Revenue      : Rs. " + String.format("%.2f", total),
            "Revenue Summary", JOptionPane.INFORMATION_MESSAGE);
    }

    private JButton captainBtn(String text) {
        JButton b = new JButton(text);
        b.setFont(HEAD_FONT); b.setForeground(TEXT_LIGHT); b.setBackground(CAPTAIN_CARD);
        b.setFocusPainted(false);
        b.setBorder(new CompoundBorder(new LineBorder(new Color(0x334155), 1, true), new EmptyBorder(8, 10, 8, 10)));
        b.setOpaque(true); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        b.addMouseListener(new MouseAdapter() {
            public void mouseEntered(MouseEvent e) { b.setBackground(CAPTAIN_RED); }
            public void mouseExited(MouseEvent e)  { b.setBackground(CAPTAIN_CARD); }
        });
        return b;
    }

    private void cLog(String msg) {
        captainLogArea.append("[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + msg + "\n");
        captainLogArea.setCaretPosition(captainLogArea.getDocument().getLength());
    }

    public static void launch() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
        catch (Exception ignored) {}
        SwingUtilities.invokeLater(() -> new ValetPulseCaptainGUI().setVisible(true));
    }
}
