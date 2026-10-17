package db;

import model.Bill;
import model.ParkingSite;
import model.User;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ReportManager
 * Handles generating and exporting structured User Registry reports and Revenue Financial reports
 * in both interactive printable HTML (with print-to-PDF support) and standard CSV (Excel-ready) formats.
 */
public class ReportManager {

    private static final DateTimeFormatter FMT_DATETIME = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm");
    private static final DateTimeFormatter FMT_DATE = DateTimeFormatter.ofPattern("dd-MMM-yyyy");
    private static final DateTimeFormatter FMT_FILE = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final DatabaseManager db;

    public ReportManager(DatabaseManager db) {
        this.db = db;
    }

    /** Returns the directory where generated reports are stored. */
    public Path getReportsDirectory() {
        Path reportsDir = Path.of(System.getProperty("user.home"), ".valetpulse", "reports");
        try {
            if (!Files.exists(reportsDir)) {
                Files.createDirectories(reportsDir);
            }
        } catch (IOException ignored) {}
        return reportsDir;
    }

    // ════════════════════════════════════════════════════════════════════
    //  1. USER DETAILS REPORTS (HTML & CSV)
    // ════════════════════════════════════════════════════════════════════

    /**
     * Exports a comprehensive User Registry Report as an interactive, printable HTML file.
     */
    public File exportUserReportHtml(List<DatabaseManager.UserStats> userStatsList, ParkingSite site) throws IOException {
        String timestamp = LocalDateTime.now().format(FMT_FILE);
        String fileName = "ValetPulse_User_Report_" + timestamp + ".html";
        File file = getReportsDirectory().resolve(fileName).toFile();

        String html = generateUserReportHtml(userStatsList, site);
        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            out.print(html);
        }

        // Also mirror to project-level reports folder if it exists
        try {
            Path localReports = Path.of("reports");
            if (!Files.exists(localReports)) Files.createDirectories(localReports);
            Files.copy(file.toPath(), localReports.resolve(fileName));
        } catch (Exception ignored) {}

        return file;
    }

    /**
     * Exports User Registry as a standard CSV file (Excel-ready).
     */
    public File exportUserReportCsv(List<DatabaseManager.UserStats> userStatsList) throws IOException {
        String timestamp = LocalDateTime.now().format(FMT_FILE);
        String fileName = "ValetPulse_User_Report_" + timestamp + ".csv";
        File file = getReportsDirectory().resolve(fileName).toFile();

        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            // CSV Header
            out.println("Username,Role,Vehicle Plate,Phone Number,Total Bookings,Total Spent (INR),Last Visit,Current Status");
            for (DatabaseManager.UserStats u : userStatsList) {
                out.printf("\"%s\",\"%s\",\"%s\",\"%s\",%d,%.2f,\"%s\",\"%s\"%n",
                        escapeCsv(u.username),
                        escapeCsv(u.role.name()),
                        escapeCsv(u.plate == null ? "N/A" : u.plate),
                        escapeCsv(u.phone == null ? "N/A" : u.phone),
                        u.totalBookings,
                        u.totalSpent,
                        escapeCsv(u.lastVisit == null ? "Never" : u.lastVisit.format(FMT_DATETIME)),
                        escapeCsv(u.isCurrentlyParked ? "PARKED IN LOT" : "OFFLINE")
                );
            }
        }

        try {
            Path localReports = Path.of("reports");
            if (!Files.exists(localReports)) Files.createDirectories(localReports);
            Files.copy(file.toPath(), localReports.resolve(fileName));
        } catch (Exception ignored) {}

        return file;
    }

    /**
     * Generates a beautifully formatted, responsive, and printable HTML User Report.
     */
    public String generateUserReportHtml(List<DatabaseManager.UserStats> userStatsList, ParkingSite site) {
        StringBuilder sb = new StringBuilder();
        LocalDateTime now = LocalDateTime.now();

        int totalUsers = userStatsList.size();
        long driversCount = userStatsList.stream().filter(u -> u.role == User.Role.DRIVER).count();
        long parkedCount = userStatsList.stream().filter(u -> u.isCurrentlyParked).count();
        double totalSpentAll = userStatsList.stream().mapToDouble(u -> u.totalSpent).sum();

        String siteName = site != null ? site.getName() : "ValetPulse Smart Parking System";
        String siteLoc = site != null ? site.getLocation() : "Commercial Complex";
        String admin = site != null ? site.getAdminName() : "Security Captain";

        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n")
          .append("<meta charset=\"UTF-8\">\n")
          .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n")
          .append("<title>ValetPulse — User Registry & Driver Details Report</title>\n")
          .append("<style>\n")
          .append("  body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; background: #0F172A; color: #F8FAFC; margin: 0; padding: 24px; }\n")
          .append("  .container { max-width: 1100px; margin: 0 auto; background: #1E293B; border-radius: 16px; border: 1px solid #334155; padding: 32px; box-shadow: 0 10px 25px rgba(0,0,0,0.5); }\n")
          .append("  .header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #334155; padding-bottom: 20px; margin-bottom: 24px; }\n")
          .append("  .logo { font-size: 26px; font-weight: 900; color: #D90429; display: flex; align-items: center; gap: 8px; }\n")
          .append("  .logo span { color: #FFFFFF; }\n")
          .append("  .meta { text-align: right; font-size: 13px; color: #94A3B8; }\n")
          .append("  .badge { background: #D90429; color: white; padding: 4px 10px; border-radius: 9999px; font-size: 11px; font-weight: 700; text-transform: uppercase; }\n")
          .append("  .kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 28px; }\n")
          .append("  .kpi-card { background: #0F172A; border: 1px solid #334155; border-radius: 12px; padding: 16px; text-align: center; }\n")
          .append("  .kpi-value { font-size: 24px; font-weight: 800; color: #F8FAFC; margin-top: 4px; }\n")
          .append("  .kpi-label { font-size: 11px; font-weight: 700; text-transform: uppercase; color: #94A3B8; letter-spacing: 0.5px; }\n")
          .append("  .card-red { border-top: 4px solid #D90429; }\n")
          .append("  .card-green { border-top: 4px solid #10B981; }\n")
          .append("  .card-blue { border-top: 4px solid #38BDF8; }\n")
          .append("  .card-amber { border-top: 4px solid #F59E0B; }\n")
          .append("  table { width: 100%; border-collapse: collapse; margin-top: 16px; font-size: 13px; }\n")
          .append("  th { background: #0F172A; color: #D90429; text-transform: uppercase; font-size: 11px; font-weight: 800; letter-spacing: 0.5px; padding: 12px 14px; text-align: left; border-bottom: 2px solid #334155; }\n")
          .append("  td { padding: 12px 14px; border-bottom: 1px solid #334155; color: #E2E8F0; }\n")
          .append("  tr:hover td { background: #283548; }\n")
          .append("  .status-active { background: #064E3B; color: #34D399; font-weight: 700; padding: 3px 8px; border-radius: 6px; font-size: 11px; }\n")
          .append("  .status-idle { background: #1E293B; color: #94A3B8; font-weight: 600; padding: 3px 8px; border-radius: 6px; font-size: 11px; border: 1px solid #475569; }\n")
          .append("  .tag-admin { background: #7F1D1D; color: #FCA5A5; font-weight: 700; padding: 2px 6px; border-radius: 4px; font-size: 10px; }\n")
          .append("  .tag-driver { background: #1E3A8A; color: #93C5FD; font-weight: 700; padding: 2px 6px; border-radius: 4px; font-size: 10px; }\n")
          .append("  .footer { margin-top: 32px; padding-top: 16px; border-top: 1px solid #334155; display: flex; justify-content: space-between; font-size: 12px; color: #64748B; }\n")
          .append("  .btn-print { background: #D90429; color: white; border: none; padding: 10px 18px; border-radius: 8px; font-weight: 700; cursor: pointer; text-decoration: none; display: inline-block; }\n")
          .append("  .btn-print:hover { background: #EF233C; }\n")
          .append("  @media print {\n")
          .append("    body { background: #FFFFFF; color: #000000; padding: 0; }\n")
          .append("    .container { background: #FFFFFF; border: none; box-shadow: none; color: #000000; padding: 10px; }\n")
          .append("    .btn-print, .no-print { display: none !important; }\n")
          .append("    th { background: #F1F5F9; color: #991B1B; border-bottom: 2px solid #CBD5E1; }\n")
          .append("    td { border-bottom: 1px solid #E2E8F0; color: #0F172A; }\n")
          .append("    .kpi-card { background: #F8FAFC; border: 1px solid #CBD5E1; }\n")
          .append("    .kpi-value { color: #0F172A; }\n")
          .append("    .logo { color: #D90429; }\n")
          .append("    .logo span { color: #0F172A; }\n")
          .append("  }\n")
          .append("</style>\n</head>\n<body>\n")
          .append("<div class=\"container\">\n")
          .append("  <div class=\"header\">\n")
          .append("    <div>\n")
          .append("      <div class=\"logo\">🅿 Valet<span>Pulse</span> <span class=\"badge\">Driver & User Registry Report</span></div>\n")
          .append("      <div style=\"color:#94A3B8; font-size: 13px; margin-top: 4px;\">").append(escapeHtml(siteName)).append(" — ").append(escapeHtml(siteLoc)).append("</div>\n")
          .append("    </div>\n")
          .append("    <div class=\"meta\">\n")
          .append("      <div><strong>Generated:</strong> ").append(now.format(FMT_DATETIME)).append("</div>\n")
          .append("      <div><strong>Captain:</strong> ").append(escapeHtml(admin)).append("</div>\n")
          .append("      <div class=\"no-print\" style=\"margin-top: 8px;\"><button class=\"btn-print\" onclick=\"window.print()\">🖨 Print / Save as PDF</button></div>\n")
          .append("    </div>\n")
          .append("  </div>\n");

        // KPI Summary Cards
        sb.append("  <div class=\"kpi-grid\">\n")
          .append("    <div class=\"kpi-card card-blue\"><div class=\"kpi-label\">Total Registered Users</div><div class=\"kpi-value\">").append(totalUsers).append("</div></div>\n")
          .append("    <div class=\"kpi-card card-green\"><div class=\"kpi-label\">Active Drivers Parked</div><div class=\"kpi-value\">").append(parkedCount).append("</div></div>\n")
          .append("    <div class=\"kpi-card card-amber\"><div class=\"kpi-label\">Total Driver Accounts</div><div class=\"kpi-value\">").append(driversCount).append("</div></div>\n")
          .append("    <div class=\"kpi-card card-red\"><div class=\"kpi-label\">Total Customer Revenue</div><div class=\"kpi-value\">Rs. ").append(String.format("%.2f", totalSpentAll)).append("</div></div>\n")
          .append("  </div>\n");

        // User Data Table
        sb.append("  <table>\n")
          .append("    <thead>\n")
          .append("      <tr>\n")
          .append("        <th>Username</th>\n")
          .append("        <th>Role</th>\n")
          .append("        <th>Vehicle Plate</th>\n")
          .append("        <th>Emergency Contact</th>\n")
          .append("        <th style=\"text-align:center;\">Total Visits</th>\n")
          .append("        <th style=\"text-align:right;\">Total Spent (₹)</th>\n")
          .append("        <th>Last Parking Activity</th>\n")
          .append("        <th>Current Status</th>\n")
          .append("      </tr>\n")
          .append("    </thead>\n")
          .append("    <tbody>\n");

        for (DatabaseManager.UserStats u : userStatsList) {
            String roleBadge = u.role == User.Role.ADMIN ? "<span class=\"tag-admin\">ADMIN</span>" : "<span class=\"tag-driver\">DRIVER</span>";
            String statusBadge = u.isCurrentlyParked
                    ? "<span class=\"status-active\">● PARKED IN LOT</span>"
                    : "<span class=\"status-idle\">OFFLINE</span>";
            String lastVisitStr = u.lastVisit == null ? "No visits yet" : u.lastVisit.format(FMT_DATETIME);

            sb.append("      <tr>\n")
              .append("        <td><strong>").append(escapeHtml(u.username)).append("</strong></td>\n")
              .append("        <td>").append(roleBadge).append("</td>\n")
              .append("        <td><code>").append(escapeHtml(u.plate == null ? "—" : u.plate)).append("</code></td>\n")
              .append("        <td>").append(escapeHtml(u.phone == null ? "—" : u.phone)).append("</td>\n")
              .append("        <td style=\"text-align:center; font-weight:700;\">").append(u.totalBookings).append("</td>\n")
              .append("        <td style=\"text-align:right; font-weight:700; color:#38BDF8;\">Rs. ").append(String.format("%.2f", u.totalSpent)).append("</td>\n")
              .append("        <td>").append(lastVisitStr).append("</td>\n")
              .append("        <td>").append(statusBadge).append("</td>\n")
              .append("      </tr>\n");
        }

        sb.append("    </tbody>\n")
          .append("  </table>\n")
          .append("  <div class=\"footer\">\n")
          .append("    <div>ValetPulse Security & Parking Management Suite • Report Hash: ").append(Integer.toHexString(now.hashCode() ^ totalUsers)).append("</div>\n")
          .append("    <div>Page 1 of 1 • Official Confidential Record</div>\n")
          .append("  </div>\n")
          .append("</div>\n")
          .append("</body>\n</html>");

        return sb.toString();
    }

    // ════════════════════════════════════════════════════════════════════
    //  2. REVENUE & FINANCIAL REPORTS (HTML & CSV)
    // ════════════════════════════════════════════════════════════════════

    /**
     * Exports a comprehensive Financial Revenue Report as an interactive, printable HTML file.
     */
    public File exportRevenueReportHtml(List<Bill> bills, ParkingSite site) throws IOException {
        String timestamp = LocalDateTime.now().format(FMT_FILE);
        String fileName = "ValetPulse_Revenue_Report_" + timestamp + ".html";
        File file = getReportsDirectory().resolve(fileName).toFile();

        String html = generateRevenueReportHtml(bills, site);
        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            out.print(html);
        }

        try {
            Path localReports = Path.of("reports");
            if (!Files.exists(localReports)) Files.createDirectories(localReports);
            Files.copy(file.toPath(), localReports.resolve(fileName));
        } catch (Exception ignored) {}

        return file;
    }

    /**
     * Exports complete transaction ledger as CSV for accounting/auditing.
     */
    public File exportRevenueReportCsv(List<Bill> bills) throws IOException {
        String timestamp = LocalDateTime.now().format(FMT_FILE);
        String fileName = "ValetPulse_Revenue_Report_" + timestamp + ".csv";
        File file = getReportsDirectory().resolve(fileName).toFile();

        try (PrintWriter out = new PrintWriter(new FileWriter(file, StandardCharsets.UTF_8))) {
            out.println("Bill ID,Plate Number,Vehicle Type,Space ID,Lot Name,Check-In,Check-Out,Duration (Mins),Rate/Hour,Total (INR),Payment Status,Payment Method,Transaction ID");
            for (Bill b : bills) {
                out.printf("%d,\"%s\",\"%s\",%d,\"%s\",\"%s\",\"%s\",%d,%.2f,%.2f,\"%s\",\"%s\",\"%s\"%n",
                        b.getBillId(),
                        escapeCsv(b.getPlateNumber()),
                        escapeCsv(b.getVehicleType()),
                        b.getSpaceId(),
                        escapeCsv(b.getLotName()),
                        b.getCheckIn() == null ? "" : b.getCheckIn().format(FMT_DATETIME),
                        b.getCheckOut() == null ? "" : b.getCheckOut().format(FMT_DATETIME),
                        b.getTotalMinutes(),
                        b.getRatePerHour(),
                        b.getTotalAmount(),
                        escapeCsv(b.getPaymentStatus()),
                        escapeCsv(b.getPaymentMethod()),
                        escapeCsv(b.getTransactionId())
                );
            }
        }

        try {
            Path localReports = Path.of("reports");
            if (!Files.exists(localReports)) Files.createDirectories(localReports);
            Files.copy(file.toPath(), localReports.resolve(fileName));
        } catch (Exception ignored) {}

        return file;
    }

    /**
     * Generates a beautifully formatted, responsive, and printable HTML Revenue Report.
     */
    public String generateRevenueReportHtml(List<Bill> bills, ParkingSite site) {
        StringBuilder sb = new StringBuilder();
        LocalDateTime now = LocalDateTime.now();

        double totalRevenue = 0;
        double carRevenue = 0;
        double bikeRevenue = 0;
        int carCount = 0;
        int bikeCount = 0;
        int totalBills = bills.size();

        Map<String, Double> paymentMethodRevenue = new LinkedHashMap<>();
        Map<String, Integer> paymentMethodCount = new LinkedHashMap<>();

        for (Bill b : bills) {
            double amt = b.getTotalAmount();
            totalRevenue += amt;

            String type = b.getVehicleType() != null ? b.getVehicleType().toUpperCase() : "CAR";
            if (type.contains("CAR")) {
                carRevenue += amt;
                carCount++;
            } else {
                bikeRevenue += amt;
                bikeCount++;
            }

            String method = b.getPaymentMethod();
            if (method == null || method.isBlank() || method.equalsIgnoreCase("PENDING")) {
                method = "Unassigned / Pending";
            }
            paymentMethodRevenue.put(method, paymentMethodRevenue.getOrDefault(method, 0.0) + amt);
            paymentMethodCount.put(method, paymentMethodCount.getOrDefault(method, 0) + 1);
        }

        double avgBill = totalBills > 0 ? (totalRevenue / totalBills) : 0;
        String siteName = site != null ? site.getName() : "ValetPulse Smart Parking System";
        String siteLoc = site != null ? site.getLocation() : "Commercial Complex";
        String admin = site != null ? site.getAdminName() : "Security Captain";

        sb.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n")
          .append("<meta charset=\"UTF-8\">\n")
          .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n")
          .append("<title>ValetPulse — Revenue & Financial Audit Report</title>\n")
          .append("<style>\n")
          .append("  body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Helvetica, Arial, sans-serif; background: #0F172A; color: #F8FAFC; margin: 0; padding: 24px; }\n")
          .append("  .container { max-width: 1100px; margin: 0 auto; background: #1E293B; border-radius: 16px; border: 1px solid #334155; padding: 32px; box-shadow: 0 10px 25px rgba(0,0,0,0.5); }\n")
          .append("  .header { display: flex; justify-content: space-between; align-items: center; border-bottom: 2px solid #334155; padding-bottom: 20px; margin-bottom: 24px; }\n")
          .append("  .logo { font-size: 26px; font-weight: 900; color: #10B981; display: flex; align-items: center; gap: 8px; }\n")
          .append("  .logo span { color: #FFFFFF; }\n")
          .append("  .meta { text-align: right; font-size: 13px; color: #94A3B8; }\n")
          .append("  .badge { background: #10B981; color: white; padding: 4px 10px; border-radius: 9999px; font-size: 11px; font-weight: 700; text-transform: uppercase; }\n")
          .append("  .kpi-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 16px; margin-bottom: 24px; }\n")
          .append("  .kpi-card { background: #0F172A; border: 1px solid #334155; border-radius: 12px; padding: 16px; text-align: center; }\n")
          .append("  .kpi-value { font-size: 24px; font-weight: 800; color: #F8FAFC; margin-top: 4px; }\n")
          .append("  .kpi-label { font-size: 11px; font-weight: 700; text-transform: uppercase; color: #94A3B8; letter-spacing: 0.5px; }\n")
          .append("  .card-green { border-top: 4px solid #10B981; }\n")
          .append("  .card-blue { border-top: 4px solid #38BDF8; }\n")
          .append("  .card-red { border-top: 4px solid #D90429; }\n")
          .append("  .card-amber { border-top: 4px solid #F59E0B; }\n")
          .append("  .breakdown-box { background: #0F172A; border: 1px solid #334155; border-radius: 12px; padding: 16px; margin-bottom: 24px; }\n")
          .append("  .breakdown-title { font-size: 13px; font-weight: 800; text-transform: uppercase; color: #38BDF8; margin-bottom: 12px; }\n")
          .append("  .breakdown-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 12px; }\n")
          .append("  .breakdown-item { background: #1E293B; padding: 12px; border-radius: 8px; border: 1px solid #334155; display: flex; justify-content: space-between; align-items: center; }\n")
          .append("  table { width: 100%; border-collapse: collapse; margin-top: 16px; font-size: 13px; }\n")
          .append("  th { background: #0F172A; color: #10B981; text-transform: uppercase; font-size: 11px; font-weight: 800; letter-spacing: 0.5px; padding: 12px 14px; text-align: left; border-bottom: 2px solid #334155; }\n")
          .append("  td { padding: 10px 14px; border-bottom: 1px solid #334155; color: #E2E8F0; }\n")
          .append("  tr:hover td { background: #283548; }\n")
          .append("  .paid-badge { background: #064E3B; color: #34D399; font-weight: 700; padding: 2px 8px; border-radius: 6px; font-size: 11px; }\n")
          .append("  .footer { margin-top: 32px; padding-top: 16px; border-top: 1px solid #334155; display: flex; justify-content: space-between; font-size: 12px; color: #64748B; }\n")
          .append("  .btn-print { background: #10B981; color: white; border: none; padding: 10px 18px; border-radius: 8px; font-weight: 700; cursor: pointer; text-decoration: none; display: inline-block; }\n")
          .append("  .btn-print:hover { background: #059669; }\n")
          .append("  @media print {\n")
          .append("    body { background: #FFFFFF; color: #000000; padding: 0; }\n")
          .append("    .container { background: #FFFFFF; border: none; box-shadow: none; color: #000000; padding: 10px; }\n")
          .append("    .btn-print, .no-print { display: none !important; }\n")
          .append("    th { background: #F1F5F9; color: #065F46; border-bottom: 2px solid #CBD5E1; }\n")
          .append("    td { border-bottom: 1px solid #E2E8F0; color: #0F172A; }\n")
          .append("    .kpi-card, .breakdown-box, .breakdown-item { background: #F8FAFC; border: 1px solid #CBD5E1; color: #0F172A; }\n")
          .append("    .kpi-value { color: #0F172A; }\n")
          .append("  }\n")
          .append("</style>\n</head>\n<body>\n")
          .append("<div class=\"container\">\n")
          .append("  <div class=\"header\">\n")
          .append("    <div>\n")
          .append("      <div class=\"logo\">💰 Valet<span>Pulse</span> <span class=\"badge\">Financial Revenue & Audit Ledger</span></div>\n")
          .append("      <div style=\"color:#94A3B8; font-size: 13px; margin-top: 4px;\">").append(escapeHtml(siteName)).append(" — ").append(escapeHtml(siteLoc)).append("</div>\n")
          .append("    </div>\n")
          .append("    <div class=\"meta\">\n")
          .append("      <div><strong>Audit Timestamp:</strong> ").append(now.format(FMT_DATETIME)).append("</div>\n")
          .append("      <div><strong>Audited By:</strong> Captain ").append(escapeHtml(admin)).append("</div>\n")
          .append("      <div class=\"no-print\" style=\"margin-top: 8px;\"><button class=\"btn-print\" onclick=\"window.print()\">🖨 Print / Save as PDF</button></div>\n")
          .append("    </div>\n")
          .append("  </div>\n");

        // KPI Summary
        sb.append("  <div class=\"kpi-grid\">\n")
          .append("    <div class=\"kpi-card card-green\"><div class=\"kpi-label\">Total Gross Revenue</div><div class=\"kpi-value\" style=\"color:#34D399;\">Rs. ").append(String.format("%.2f", totalRevenue)).append("</div></div>\n")
          .append("    <div class=\"kpi-card card-blue\"><div class=\"kpi-label\">Completed Transactions</div><div class=\"kpi-value\">").append(totalBills).append("</div></div>\n")
          .append("    <div class=\"kpi-card card-red\"><div class=\"kpi-label\">Car Parking Revenue</div><div class=\"kpi-value\">Rs. ").append(String.format("%.2f", carRevenue)).append("<div style=\"font-size:11px; color:#94A3B8;\">(").append(carCount).append(" cars)</div></div></div>\n")
          .append("    <div class=\"kpi-card card-amber\"><div class=\"kpi-label\">Bike Parking Revenue</div><div class=\"kpi-value\">Rs. ").append(String.format("%.2f", bikeRevenue)).append("<div style=\"font-size:11px; color:#94A3B8;\">(").append(bikeCount).append(" bikes)</div></div></div>\n")
          .append("  </div>\n");

        // Payment Methods Breakdown Box
        sb.append("  <div class=\"breakdown-box\">\n")
          .append("    <div class=\"breakdown-title\">💳 Payment Collection Breakdown by Channel</div>\n")
          .append("    <div class=\"breakdown-grid\">\n");

        for (Map.Entry<String, Double> entry : paymentMethodRevenue.entrySet()) {
            int cnt = paymentMethodCount.getOrDefault(entry.getKey(), 0);
            sb.append("      <div class=\"breakdown-item\">\n")
              .append("        <div><strong>").append(escapeHtml(entry.getKey())).append("</strong><div style=\"font-size:11px; color:#94A3B8;\">").append(cnt).append(" transactions</div></div>\n")
              .append("        <div style=\"font-weight:800; color:#38BDF8;\">Rs. ").append(String.format("%.2f", entry.getValue())).append("</div>\n")
              .append("      </div>\n");
        }

        sb.append("    </div>\n")
          .append("  </div>\n");

        // Transaction Ledger Table
        sb.append("  <table>\n")
          .append("    <thead>\n")
          .append("      <tr>\n")
          .append("        <th>Bill #</th>\n")
          .append("        <th>Vehicle Plate</th>\n")
          .append("        <th>Type</th>\n")
          .append("        <th>Space</th>\n")
          .append("        <th>Check-In</th>\n")
          .append("        <th>Check-Out</th>\n")
          .append("        <th>Rate/Hr</th>\n")
          .append("        <th style=\"text-align:right;\">Amount (₹)</th>\n")
          .append("        <th>Payment Mode</th>\n")
          .append("        <th>Transaction ID</th>\n")
          .append("      </tr>\n")
          .append("    </thead>\n")
          .append("    <tbody>\n");

        for (Bill b : bills) {
            sb.append("      <tr>\n")
              .append("        <td><strong>BILL-").append(String.format("%04d", b.getBillId())).append("</strong></td>\n")
              .append("        <td><code>").append(escapeHtml(b.getPlateNumber())).append("</code></td>\n")
              .append("        <td>").append(escapeHtml(b.getVehicleType())).append("</td>\n")
              .append("        <td>#").append(b.getSpaceId()).append("</td>\n")
              .append("        <td>").append(b.getCheckIn() == null ? "—" : b.getCheckIn().format(FMT_DATETIME)).append("</td>\n")
              .append("        <td>").append(b.getCheckOut() == null ? "—" : b.getCheckOut().format(FMT_DATETIME)).append("</td>\n")
              .append("        <td>Rs.").append(String.format("%.0f", b.getRatePerHour())).append("</td>\n")
              .append("        <td style=\"text-align:right; font-weight:800; color:#10B981;\">Rs. ").append(String.format("%.2f", b.getTotalAmount())).append("</td>\n")
              .append("        <td><span class=\"paid-badge\">").append(escapeHtml(b.getPaymentMethod())).append("</span></td>\n")
              .append("        <td><span style=\"font-family:monospace; font-size:11px;\">").append(escapeHtml(b.getTransactionId())).append("</span></td>\n")
              .append("      </tr>\n");
        }

        sb.append("    </tbody>\n")
          .append("  </table>\n")
          .append("  <div class=\"footer\">\n")
          .append("    <div>ValetPulse Financial Engine • Generated automatically from live billing ledger</div>\n")
          .append("    <div>Official Audit Record • Signed by: ").append(escapeHtml(admin)).append("</div>\n")
          .append("  </div>\n")
          .append("</div>\n")
          .append("</body>\n</html>");

        return sb.toString();
    }

    private static String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;")
                    .replace("'", "&#39;");
    }

    private static String escapeCsv(String input) {
        if (input == null) return "";
        return input.replace("\"", "\"\"");
    }
}
