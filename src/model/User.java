package model;

/**
 * User model representing Drivers and Administrators.
 */
public class User {

    public enum Role {
        ADMIN, DRIVER
    }

    private String username;
    private String passwordHash;   // stores SHA-256 hash, never plain text
    private Role role;
    private String vehiclePlate;   // optional: null for admin
    private String phoneNumber;    // Emergency contact number

    public User(String username, String passwordHash, Role role, String vehiclePlate, String phoneNumber) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
        this.vehiclePlate = vehiclePlate;
        this.phoneNumber = (phoneNumber == null || phoneNumber.isEmpty()) ? "+91-9876543210" : phoneNumber;
    }

    public User(String username, String passwordHash, Role role, String vehiclePlate) {
        this(username, passwordHash, role, vehiclePlate, "+91-9876543210");
    }

    public String getUsername()      { return username; }
    public String getPasswordHash()  { return passwordHash; }
    public Role getRole()            { return role; }
    public String getVehiclePlate()  { return vehiclePlate; }
    public String getPhoneNumber()   { return phoneNumber; }
    public void   setPhoneNumber(String p) { this.phoneNumber = p != null ? p : "+91-9876543210"; }
    public boolean isAdmin()         { return role == Role.ADMIN; }

    @Override
    public String toString() {
        return String.format("[User] %s | Role: %s | Plate: %s | Phone: %s",
                username, role, vehiclePlate == null ? "N/A" : vehiclePlate, phoneNumber);
    }
}
