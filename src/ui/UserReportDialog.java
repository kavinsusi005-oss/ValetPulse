package ui;

import db.DatabaseManager;
import db.ReportManager;
import model.ParkingSite;
import model.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * UserReportDialog
 * Interactive window for administrators to inspect driver details,
 * search users, and share/export professional reports (HTML/PDF and CSV).
 */
public class UserReportDialog extends JDialog {

    private final DatabaseManager db;
    private final ReportManager reportManager;
    private final ParkingSite site;

    private static final Color BG_DARK = new Color(0x0F, 0x17, 0x2A);
    private static final Color CARD_DARK = new Color(0x1E, 0x29, 0x3B);
    private static final Color ACCENT_RED = new Color(0xD9, 0x04, 0x29);
    private static final Color ACCENT_GREEN = new Color(0x10, 0xB9, 0x81);
    private static final Color TEXT_WHITE = new Color(0xFF, 0xFF, 0xFF);
    private static final Color TEXT_MUTED = new Color(0x94, 0xA3, 0xB8);
    private static final Color BORDER_COLOR = new Color(0x33, 0x41, 0x55);

    private static final Font TITLE_FONT = new Font("Segoe UI", Font.BOLD, 18);
    private static final Font HEAD_FONT = new Font("Segoe UI", Font.BOLD, 12);
    private static final Font BODY_FONT = new Font("Segoe UI", Font.PLAIN, 12);

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");

    private DefaultTableModel tableModel;
    private JTable userTable;
    private TableRowSorter<DefaultTableModel> sorter;
    private List<DatabaseManager.UserStats> currentStats;

    public UserReportDialog(Frame owner, DatabaseManager db, ParkingSite site) {
        super(owner, "ValetPulse — User Registry & Driver Reports", true);
        this.db = db;
        this.reportManager = new ReportManager(db);
        this.site = site;

        setSize(1000, 640);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BG_DARK);

        // Header Panel
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0x02, 0x06, 0x17));
        header.setBorder(new EmptyBorder(14, 20, 14, 20));

        JLabel titleLbl = new JLabel("👥 User Registry & Driver Details");
        titleLbl.setFont(TITLE_FONT);
        titleLbl.setForeground(ACCENT_RED);

        JLabel subLbl = new JLabel("Inspect customer profiles, check total spend & visits, and share official reports");
        subLbl.setFont(BODY_FONT);
        subLbl.setForeground(TEXT_MUTED);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        titleBox.add(titleLbl);
        titleBox.add(subLbl);
        header.add(titleBox, BorderLayout.WEST);

        // Search Bar in Header
        JPanel searchBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        searchBox.setOpaque(false);
        JLabel searchLbl = new JLabel("🔍 Search:");
        searchLbl.setFont(HEAD_FONT);
        searchLbl.setForeground(TEXT_WHITE);

        JTextField searchField = new JTextField(16);
        searchField.setFont(BODY_FONT);
        searchField.setBackground(CARD_DARK);
        searchField.setForeground(TEXT_WHITE);
        searchField.setCaretColor(TEXT_WHITE);
        searchField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_COLOR, 1),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)
        ));
        searchBox.add(searchLbl);
        searchBox.add(searchField);
        header.add(searchBox, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);

        // Main Content Area
        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setOpaque(false);
        content.setBorder(new EmptyBorder(14, 18, 14, 18));

        // KPI Summary Cards
        currentStats = db.getUserStatistics();
        JPanel kpiPanel = buildKpiPanel(currentStats);
        content.add(kpiPanel, BorderLayout.NORTH);

        // Table
        String[] cols = {"Username", "Role", "Vehicle Plate", "Phone Number", "Total Visits", "Total Spent", "Last Visit", "Status"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        userTable = new JTable(tableModel);
        userTable.setFont(BODY_FONT);
        userTable.setRowHeight(32);
        userTable.setBackground(CARD_DARK);
        userTable.setForeground(TEXT_WHITE);
        userTable.setGridColor(BORDER_COLOR);
        userTable.setSelectionBackground(ACCENT_RED);
        userTable.setSelectionForeground(TEXT_WHITE);

        sorter = new TableRowSorter<>(tableModel);
        userTable.setRowSorter(sorter);

        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            private void filter() {
                String text = searchField.getText().trim();
                if (text.isEmpty()) sorter.setRowFilter(null);
                else sorter.setRowFilter(RowFilter.regexFilter("(?i)" + text));
            }
        });

        // Header Styling
        JTableHeader th = userTable.getTableHeader();
        th.setFont(new Font("Segoe UI", Font.BOLD, 12));
        th.setPreferredSize(new Dimension(0, 36));
        th.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                l.setBackground(new Color(0x02, 0x06, 0x17));
                l.setForeground(ACCENT_RED);
                l.setFont(new Font("Segoe UI", Font.BOLD, 12));
                l.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 1, BORDER_COLOR));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        });

        // Cell Renderer for Status
        userTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                l.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
                String status = String.valueOf(t.getValueAt(r, 7));

                if (status.contains("PARKED")) {
                    l.setBackground(new Color(0x06, 0x4E, 0x3B));
                    l.setForeground(new Color(0x34, 0xD3, 0x99));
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

        populateTable(currentStats);

        JScrollPane scrollPane = new JScrollPane(userTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDER_COLOR, 1));
        scrollPane.getViewport().setBackground(BG_DARK);
        content.add(scrollPane, BorderLayout.CENTER);

        add(content, BorderLayout.CENTER);

        // Bottom Actions Bar
        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        bottomBar.setBackground(new Color(0x02, 0x06, 0x17));
        bottomBar.setBorder(new EmptyBorder(6, 16, 6, 16));

        JButton btnHtml = pillButton("🖨 Share / Export HTML (PDF)", ACCENT_RED);
        btnHtml.addActionListener(e -> exportHtmlReport());

        JButton btnCsv = pillButton("📊 Export CSV (Excel)", new Color(0x02, 0x84, 0xC7));
        btnCsv.addActionListener(e -> exportCsvReport());

        JButton btnCopy = pillButton("📋 Copy Summary", new Color(0x47, 0x55, 0x69));
        btnCopy.addActionListener(e -> copySummaryToClipboard());

        JButton btnClose = pillButton("Close", new Color(0x33, 0x41, 0x55));
        btnClose.addActionListener(e -> dispose());

        bottomBar.add(btnHtml);
        bottomBar.add(btnCsv);
        bottomBar.add(btnCopy);
        bottomBar.add(btnClose);

        add(bottomBar, BorderLayout.SOUTH);
    }

    private JPanel buildKpiPanel(List<DatabaseManager.UserStats> stats) {
        JPanel p = new JPanel(new GridLayout(1, 4, 12, 0));
        p.setOpaque(false);

        int total = stats.size();
        long drivers = stats.stream().filter(u -> u.role == User.Role.DRIVER).count();
        long parked = stats.stream().filter(u -> u.isCurrentlyParked).count();
        double spent = stats.stream().mapToDouble(u -> u.totalSpent).sum();

        p.add(kpiCard("Total Users", String.valueOf(total), new Color(0x38, 0xBD, 0xF8)));
        p.add(kpiCard("Active Parked", String.valueOf(parked), ACCENT_GREEN));
        p.add(kpiCard("Driver Accounts", String.valueOf(drivers), new Color(0xF5, 0x9E, 0x0B)));
        p.add(kpiCard("Customer Revenue", "Rs. " + String.format("%.2f", spent), ACCENT_RED));
        return p;
    }

    private JPanel kpiCard(String label, String value, Color accent) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(CARD_DARK);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, accent),
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER_COLOR, 1),
                        new EmptyBorder(10, 12, 10, 12)
                )
        ));

        JLabel valLbl = new JLabel(value);
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 18));
        valLbl.setForeground(TEXT_WHITE);

        JLabel lblLbl = new JLabel(label.toUpperCase());
        lblLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblLbl.setForeground(TEXT_MUTED);

        card.add(lblLbl, BorderLayout.NORTH);
        card.add(valLbl, BorderLayout.CENTER);
        return card;
    }

    private void populateTable(List<DatabaseManager.UserStats> stats) {
        tableModel.setRowCount(0);
        for (DatabaseManager.UserStats u : stats) {
            String roleStr = u.role == User.Role.ADMIN ? "ADMIN" : "DRIVER";
            String lastVisitStr = u.lastVisit == null ? "Never" : u.lastVisit.format(FMT);
            String statusStr = u.isCurrentlyParked ? "● PARKED IN LOT" : "OFFLINE";

            tableModel.addRow(new Object[]{
                    u.username,
                    roleStr,
                    u.plate == null ? "—" : u.plate,
                    u.phone == null ? "—" : u.phone,
                    u.totalBookings,
                    "Rs. " + String.format("%.2f", u.totalSpent),
                    lastVisitStr,
                    statusStr
            });
        }
    }

    private void exportHtmlReport() {
        try {
            File reportFile = reportManager.exportUserReportHtml(currentStats, site);
            int choice = JOptionPane.showOptionDialog(this,
                    "✅ User Registry Report Generated Successfully!\n\n"
                    + "File Location:\n" + reportFile.getAbsolutePath() + "\n\n"
                    + "Would you like to open it now in your browser to view or print as PDF?",
                    "Report Exported",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null,
                    new String[]{"🌐 Open in Browser", "📁 Open Folder", "Done"},
                    "🌐 Open in Browser");

            if (choice == 0) {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(reportFile.toURI());
            } else if (choice == 1) {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(reportFile.getParentFile());
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error generating HTML report: " + ex.getMessage(),
                    "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void exportCsvReport() {
        try {
            File reportFile = reportManager.exportUserReportCsv(currentStats);
            int choice = JOptionPane.showOptionDialog(this,
                    "✅ User Registry CSV Spreadsheet Generated!\n\n"
                    + "File Location:\n" + reportFile.getAbsolutePath() + "\n\n"
                    + "Would you like to open the spreadsheet file now?",
                    "CSV Exported",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null,
                    new String[]{"📊 Open Spreadsheet", "📁 Open Folder", "Done"},
                    "📊 Open Spreadsheet");

            if (choice == 0) {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(reportFile);
            } else if (choice == 1) {
                if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(reportFile.getParentFile());
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error exporting CSV: " + ex.getMessage(),
                    "Export Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void copySummaryToClipboard() {
        StringBuilder sb = new StringBuilder();
        sb.append("VALETPULSE USER REGISTRY SUMMARY REPORT\n");
        sb.append("=========================================\n");
        sb.append("Total Users: ").append(currentStats.size()).append("\n");
        long parked = currentStats.stream().filter(u -> u.isCurrentlyParked).count();
        sb.append("Currently Parked: ").append(parked).append("\n\n");
        sb.append(String.format("%-15s %-10s %-15s %-15s %-10s%n", "USERNAME", "ROLE", "PLATE", "PHONE", "VISITS"));
        sb.append("----------------------------------------------------------------------\n");
        for (DatabaseManager.UserStats u : currentStats) {
            sb.append(String.format("%-15s %-10s %-15s %-15s %-10d%n",
                    u.username, u.role, u.plate == null ? "N/A" : u.plate, u.phone == null ? "N/A" : u.phone, u.totalBookings));
        }

        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
        JOptionPane.showMessageDialog(this, "📋 User registry summary copied to clipboard!",
                "Copied", JOptionPane.INFORMATION_MESSAGE);
    }

    private JButton pillButton(String text, Color bg) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (getModel().isPressed()) g2.setColor(bg.darker());
                else if (getModel().isRollover()) g2.setColor(bg.brighter());
                else g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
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
        b.setPreferredSize(new Dimension(b.getPreferredSize().width + 16, 36));
        return b;
    }
}
