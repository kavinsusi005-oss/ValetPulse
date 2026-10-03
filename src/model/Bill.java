package model;

import java.time.LocalDateTime;
import java.time.Duration;
import java.time.format.DateTimeFormatter;

/**
 * Represents a generated bill with Online Payment Gateway & Scan & Pay Integration.
 *
 * DS Used: Duration (time calculation), Math.ceil (round-up billing)
 */
public class Bill {

    private static int nextBillId = 1;

    private int    billId;
    private String plateNumber;
    private int    spaceId;
    private int    lotId;
    private String lotName;
    private String vehicleType;

    private LocalDateTime checkIn;
    private LocalDateTime checkOut;

    private long   totalMinutes;
    private double ratePerHour;
    private double totalAmount;

    // Online Payment Gateway Fields
    private String paymentStatus;   // "UNPAID", "PAID_UPI", "PAID_CARD", "PAID_CASH"
    private String paymentMethod;  // "UPI / Scan & Pay", "Credit Card", "Net Banking", "Cash"
    private String transactionId;  // e.g. TXN-89201920
    private String gatePassCode;   // QR / Gate Barcode Pass string

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    public Bill(String plateNumber, int spaceId, int lotId, String lotName,
                String vehicleType, LocalDateTime checkIn, LocalDateTime checkOut,
                double ratePerHour) {
        this.billId        = nextBillId++;
        this.plateNumber   = plateNumber;
        this.spaceId       = spaceId;
        this.lotId         = lotId;
        this.lotName       = lotName;
        this.vehicleType   = vehicleType;
        this.checkIn       = checkIn;
        this.checkOut      = checkOut;
        this.ratePerHour   = ratePerHour;

        // Calculate duration and amount
        this.totalMinutes  = Duration.between(checkIn, checkOut).toMinutes();
        long hours         = Math.max(1, (long) Math.ceil(totalMinutes / 60.0));
        this.totalAmount   = hours * ratePerHour;

        // Default Payment State
        this.paymentStatus  = "UNPAID";
        this.paymentMethod  = "PENDING";
        this.transactionId  = "NONE";
        this.gatePassCode   = "GP-PENDING";
    }

    /** Constructor used when loading from file (restores billId) */
    public Bill(int billId, String plateNumber, int spaceId, int lotId, String lotName,
                String vehicleType, LocalDateTime checkIn, LocalDateTime checkOut,
                double ratePerHour, String paymentStatus, String paymentMethod, String transactionId) {
        this(plateNumber, spaceId, lotId, lotName, vehicleType, checkIn, checkOut, ratePerHour);
        this.billId         = billId;
        this.paymentStatus  = paymentStatus == null ? "UNPAID" : paymentStatus;
        this.paymentMethod  = paymentMethod == null ? "NONE" : paymentMethod;
        this.transactionId  = transactionId == null ? "NONE" : transactionId;
        if (!"UNPAID".equals(this.paymentStatus)) {
            this.gatePassCode = "PASS-" + String.format("%04d", billId) + "-VERIFIED";
        }
    }

    /**
     * Executes Online Payment Gateway verification & marks bill as PAID.
     */
    public void markAsPaid(String method, String txnId) {
        this.paymentStatus = "PAID";
        this.paymentMethod = method;
        this.transactionId = txnId;
        this.gatePassCode  = "EXIT-PASS-VALETPULSE-" + String.format("%04d", billId) + "-OK";
        System.out.println("  [✓] PAYMENT SUCCESSFUL: Bill #" + billId + " paid via " + method + " (Txn: " + txnId + ")");
    }

    /** Returns UPI Scan & Pay Deep Link URI */
    public String getUpiScanAndPayUri() {
        return String.format("upi://pay?pa=valetpulse@upi&pn=ValetPulse+Parking&am=%.2f&tr=BILL-%04d&mc=7523",
                totalAmount, billId);
    }

    public void printReceipt() {
        String line = "+--------------------------------------------+";
        System.out.println("\n" + line);
        System.out.println("|      VALETPULSE INVOICE & GATE PASS        |");
        System.out.println(line);
        System.out.printf("|  Bill No     : %-28s|%n", "BILL-" + String.format("%04d", billId));
        System.out.printf("|  Vehicle     : %-28s|%n", plateNumber + " (" + vehicleType + ")");
        System.out.printf("|  Parking Lot : %-28s|%n", lotName + " (Lot #" + lotId + ")");
        System.out.printf("|  Space No    : %-28s|%n", "#" + spaceId);
        System.out.println(line);
        System.out.printf("|  Check-In    : %-28s|%n", checkIn.format(FMT));
        System.out.printf("|  Check-Out   : %-28s|%n", checkOut.format(FMT));
        long billedHours = Math.max(1, (long) Math.ceil(totalMinutes / 60.0));
        System.out.printf("|  Duration    : %-28s|%n", totalMinutes + " min (" + billedHours + " hr billed)");
        System.out.println(line);
        System.out.printf("|  Rate        : Rs. %-24s|%n", String.format("%.2f / hour", ratePerHour));
        System.out.printf("|  TOTAL AMOUNT: Rs. %-24s|%n", String.format("%.2f", totalAmount));
        System.out.println(line);
        System.out.printf("|  PAY STATUS  : %-28s|%n", paymentStatus + " (" + paymentMethod + ")");
        System.out.printf("|  TXN ID      : %-28s|%n", transactionId);
        System.out.printf("|  GATE PASS   : %-28s|%n", gatePassCode);
        System.out.println(line);
        System.out.println("|  Scan Gate Pass QR at Exit Barrier to Leave |");
        System.out.println(line + "\n");
    }

    // Getters
    public int    getBillId()          { return billId; }
    public String getPlateNumber()     { return plateNumber; }
    public int    getSpaceId()         { return spaceId; }
    public int    getLotId()           { return lotId; }
    public String getLotName()         { return lotName; }
    public String getVehicleType()     { return vehicleType; }
    public LocalDateTime getCheckIn()  { return checkIn; }
    public LocalDateTime getCheckOut() { return checkOut; }
    public long   getTotalMinutes()    { return totalMinutes; }
    public double getRatePerHour()     { return ratePerHour; }
    public double getTotalAmount()     { return totalAmount; }
    public String getPaymentStatus()   { return paymentStatus; }
    public String getPaymentMethod()   { return paymentMethod; }
    public String getTransactionId()   { return transactionId; }
    public String getGatePassCode()    { return gatePassCode; }

    @Override
    public String toString() {
        return String.format("[Bill #%04d] Plate: %s | Amount: Rs. %.2f | Status: %s (%s)",
                billId, plateNumber, totalAmount, paymentStatus, paymentMethod);
    }
}
