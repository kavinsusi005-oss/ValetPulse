package ui;

import db.DatabaseManager;
import db.ReportManager;
import model.Bill;
import model.ParkingSite;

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
import java.util.Map;

/**
 * RevenueAnalyticsDialog
 * Interactive dashboard for checking detailed revenue analytics,
 * vehicle-type breakdown, payment method collections, transaction logs,
 * and exporting professional financial reports (HTML & CSV).
 */
public class RevenueAnalyticsDialog extends JDialog {

    private final DatabaseManager db;
    private final ReportManager reportManager;
    private final ParkingSite site;

    private static final Color BG_DARK = new Color(0x0F, 0x17, 0x2A);
    private static final Color CARD_DARK = new Color(0x1E, 0x29, 0x3B);
    private static final Color ACCENT_GREEN = new Color(0x10, 0xB9, 0x81);
    private static final Color ACCENT_RED = new Color(0xD9, 0x04, 0x29);
    private static final Color ACCENT_BLUE = new Color(0x38, 0xBD, 0xF8);
    private static final Color TEXT_WHITE = new Color(0xFF, 0xFF, 0xFF);
    private static final Color TEXT_MUTED = new Color(0x94, 0xA3, 0xB8);
    private static final Color BORDER_COLOR = new Color(0x33, 0x41, 0x55);

    private static final Font TITLE_FONT = new Font("Segoe UI", Font.BOLD, 18);
    private static final Font HEAD_FONT = new Font("Segoe UI", Font.BOLD, 12);
    private static final Font BODY_FONT = new Font("Segoe UI", Font.PLAIN, 12);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd-MMM HH:mm");

    private DefaultTableModel tableModel;
    private JTable ledgerTable;
    private TableRowSorter<DefaultTableModel> sorter;
    private List<Bill> bills;
    private DatabaseManager.RevenueSummary summary;

    public RevenueAnalyticsDialog(Frame owner, DatabaseManager db, ParkingSite site) {
        super(owner, "ValetPulse — Revenue Analytics & Financial Audit Ledger", true);
        this.db = db;
        this.reportManager = new ReportManager(db);
        this.site = site;

        setSize(1060, 680);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(BG_DARK);

        this.bills = db.loadBills();
        this.summary = db.getRevenueSummary();

        // Header Panel
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(new Color(0x02, 0x06, 0x17));
        header.setBorder(new EmptyBorder(14, 20, 14, 20));

        JLabel titleLbl = new JLabel("💰 Revenue Analytics & Financial Audit Ledger");
        titleLbl.setFont(TITLE_FONT);
        titleLbl.setForeground(ACCENT_GREEN);

        JLabel subLbl = new JLabel("Track gross collections, breakdown by vehicle type & payment channels, and audit transactions");
        subLbl.setFont(BODY_FONT);
        subLbl.setForeground(TEXT_MUTED);

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 2));
        titleBox.setOpaque(false);
        titleBox.add(titleLbl);
        titleBox.add(subLbl);
        header.add(titleBox, BorderLayout.WEST);

        // Search Ledger
        JPanel searchBox = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        searchBox.setOpaque(false);
        JLabel searchLbl = new JLabel("🔍 Filter Ledger:");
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

        // Main Center Panel
        JPanel mainPanel = new JPanel(new BorderLayout(0, 12));
        mainPanel.setOpaque(false);
        mainPanel.setBorder(new EmptyBorder(14, 18, 14, 18));

        // Top Section: KPI Grid + Payment Channel breakdown
        JPanel topAnalytics = new JPanel(new BorderLayout(0, 10));
        topAnalytics.setOpaque(false);

        // KPI Cards Grid (4 Cards)
        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 12, 0));
        kpiGrid.setOpaque(false);
        kpiGrid.add(metricCard("Gross Total Revenue", "Rs. " + String.format("%.2f", summary.totalRevenue), ACCENT_GREEN));
        kpiGrid.add(metricCard("Completed Bills", summary.totalBillsCount + " Invoices", ACCENT_BLUE));
        kpiGrid.add(metricCard("Car Revenue", "Rs. " + String.format("%.2f", summary.carRevenue) + " (" + summary.carCount + ")", ACCENT_RED));
        kpiGrid.add(metricCard("Bike Revenue", "Rs. " + String.format("%.2f", summary.bikeRevenue) + " (" + summary.bikeCount + ")", new Color(0xF5, 0x9E, 0x0B)));
        topAnalytics.add(kpiGrid, BorderLayout.NORTH);

        // Payment Channel Breakdown Panel
        JPanel paymentChannels = buildPaymentChannelsPanel(summary);
        topAnalytics.add(paymentChannels, BorderLayout.SOUTH);

        mainPanel.add(topAnalytics, BorderLayout.NORTH);

        // Transaction Ledger Table
        String[] cols = {"Bill #", "Plate #", "Type", "Space", "Lot", "Check-In", "Check-Out", "Rate/Hr", "Amount (₹)", "Payment Method", "Txn ID"};
        tableModel = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };

        ledgerTable = new JTable(tableModel);
        ledgerTable.setFont(BODY_FONT);
        ledgerTable.setRowHeight(30);
        ledgerTable.setBackground(CARD_DARK);
        ledgerTable.setForeground(TEXT_WHITE);
        ledgerTable.setGridColor(BORDER_COLOR);
        ledgerTable.setSelectionBackground(ACCENT_GREEN);
        ledgerTable.setSelectionForeground(TEXT_WHITE);

        sorter = new TableRowSorter<>(tableModel);
        ledgerTable.setRowSorter(sorter);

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
        JTableHeader th = ledgerTable.getTableHeader();
        th.setFont(new Font("Segoe UI", Font.BOLD, 12));
        th.setPreferredSize(new Dimension(0, 34));
        th.setDefaultRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                l.setBackground(new Color(0x02, 0x06, 0x17));
                l.setForeground(ACCENT_GREEN);
                l.setFont(new Font("Segoe UI", Font.BOLD, 11));
                l.setBorder(BorderFactory.createMatteBorder(0, 0, 2, 1, BORDER_COLOR));
                l.setHorizontalAlignment(SwingConstants.LEFT);
                return l;
            }
        });

        // Cell Renderer
        ledgerTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                l.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
                l.setBackground(r % 2 == 0 ? CARD_DARK : BG_DARK);
                l.setForeground(TEXT_WHITE);

                if (c == 8) { // Amount column
                    l.setForeground(new Color(0x34, 0xD3, 0x99));
                    l.setFont(new Font("Segoe UI", Font.BOLD, 12));
                }

                if (sel) {
                    l.setBackground(new Color(0x06, 0x5F, 0x46));
                    l.setForeground(TEXT_WHITE);
                }
                return l;
            }
        });

        populateLedger(bills);

        JScrollPane scrollPane = new JScrollPane(ledgerTable);
        scrollPane.setBorder(BorderFactory.createLineBorder(BORDER_COLOR, 1));
        scrollPane.getViewport().setBackground(BG_DARK);
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        add(mainPanel, BorderLayout.CENTER);

        // Bottom Actions Bar
        JPanel bottomBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        bottomBar.setBackground(new Color(0x02, 0x06, 0x17));
        bottomBar.setBorder(new EmptyBorder(6, 16, 6, 16));

        JButton btnHtml = pillButton("📈 Share / Export Audit Report (HTML & PDF)", ACCENT_GREEN);
        btnHtml.addActionListener(e -> exportHtmlReport());

        JButton btnCsv = pillButton("📑 Export Ledger (CSV)", new Color(0x02, 0x84, 0xC7));
        btnCsv.addActionListener(e -> exportCsvReport());

        JButton btnCopy = pillButton("📋 Copy Revenue Summary", new Color(0x47, 0x55, 0x69));
        btnCopy.addActionListener(e -> copySummaryToClipboard());

        JButton btnClose = pillButton("Close", new Color(0x33, 0x41, 0x55));
        btnClose.addActionListener(e -> dispose());

        bottomBar.add(btnHtml);
        bottomBar.add(btnCsv);
        bottomBar.add(btnCopy);
        bottomBar.add(btnClose);

        add(bottomBar, BorderLayout.SOUTH);
    }

    private JPanel metricCard(String label, String value, Color accent) {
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
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 17));
        valLbl.setForeground(TEXT_WHITE);

        JLabel lblLbl = new JLabel(label.toUpperCase());
        lblLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lblLbl.setForeground(TEXT_MUTED);

        card.add(lblLbl, BorderLayout.NORTH);
        card.add(valLbl, BorderLayout.CENTER);
        return card;
    }

    private JPanel buildPaymentChannelsPanel(DatabaseManager.RevenueSummary summary) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0x13, 0x1D, 0x31));
        p.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COLOR, 1),
                new EmptyBorder(10, 14, 10, 14)
        ));

        JLabel title = new JLabel("💳 PAYMENT CHANNEL BREAKDOWN");
        title.setFont(new Font("Segoe UI", Font.BOLD, 11));
        title.setForeground(ACCENT_BLUE);
        p.add(title, BorderLayout.NORTH);

        JPanel items = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 6));
        items.setOpaque(false);

        for (Map.Entry<String, Double> entry : summary.paymentMethodTotals.entrySet()) {
            int count = summary.paymentMethodCounts.getOrDefault(entry.getKey(), 0);
            JLabel itemLbl = new JLabel(String.format("● %s: Rs. %.2f (%d bills)", entry.getKey(), entry.getValue(), count));
            itemLbl.setFont(BODY_FONT);
            itemLbl.setForeground(TEXT_WHITE);
            items.add(itemLbl);
        }

        p.add(items, BorderLayout.CENTER);
        return p;
    }

    private void populateLedger(List<Bill> bills) {
        tableModel.setRowCount(0);
        for (Bill b : bills) {
            String checkInStr = b.getCheckIn() != null ? b.getCheckIn().format(FMT) : "—";
            String checkOutStr = b.getCheckOut() != null ? b.getCheckOut().format(FMT) : "—";

            tableModel.addRow(new Object[]{
                    "BILL-" + String.format("%04d", b.getBillId()),
                    b.getPlateNumber(),
                    b.getVehicleType(),
                    "#" + b.getSpaceId(),
                    b.getLotName(),
                    checkInStr,
                    checkOutStr,
                    "Rs. " + String.format("%.0f", b.getRatePerHour()),
                    "Rs. " + String.format("%.2f", b.getTotalAmount()),
                    b.getPaymentMethod(),
                    b.getTransactionId()
            });
        }
    }

    private void exportHtmlReport() {
        try {
            File reportFile = reportManager.exportRevenueReportHtml(bills, site);
            int choice = JOptionPane.showOptionDialog(this,
                    "✅ Financial Revenue Audit Report Generated!\n\n"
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
            File reportFile = reportManager.exportRevenueReportCsv(bills);
            int choice = JOptionPane.showOptionDialog(this,
                    "✅ Financial Revenue Ledger CSV Generated!\n\n"
                    + "File Location:\n" + reportFile.getAbsolutePath() + "\n\n"
                    + "Would you like to open the ledger file in Excel / spreadsheet now?",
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
        sb.append("VALETPULSE FINANCIAL REVENUE SUMMARY\n");
        sb.append("=====================================\n");
        sb.append("Total Gross Revenue : Rs. ").append(String.format("%.2f", summary.totalRevenue)).append("\n");
        sb.append("Completed Bills     : ").append(summary.totalBillsCount).append("\n");
        sb.append("Car Parking Revenue : Rs. ").append(String.format("%.2f", summary.carRevenue)).append(" (").append(summary.carCount).append(" cars)\n");
        sb.append("Bike Parking Revenue: Rs. ").append(String.format("%.2f", summary.bikeRevenue)).append(" (").append(summary.bikeCount).append(" bikes)\n\n");
        sb.append("Collections by Channel:\n");
        for (Map.Entry<String, Double> e : summary.paymentMethodTotals.entrySet()) {
            sb.append(String.format("  - %-20s: Rs. %.2f (%d bills)%n", e.getKey(), e.getValue(), summary.paymentMethodCounts.getOrDefault(e.getKey(), 0)));
        }

        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
        JOptionPane.showMessageDialog(this, "📋 Financial summary copied to clipboard!",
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
