package model;

import java.time.LocalDateTime;

public class ParkingSpace implements Comparable<ParkingSpace> {

    public enum Status {
        FREE, OCCUPIED, RESERVED, MAINTENANCE
    }

    private int id;
    private String type;          // matches VehicleType name: "CAR", "BIKE"
    private Status status;
    private double distanceFromEntrance;

    // Billing tracking
    private String occupiedByPlate;
    private LocalDateTime occupiedSince;

    public ParkingSpace(int id, String type, double distanceFromEntrance) {
        this.id = id;
        this.type = type;
        this.status = Status.FREE;
        this.distanceFromEntrance = distanceFromEntrance;
    }

    public void occupy(String plateNumber) {
        this.status = Status.OCCUPIED;
        this.occupiedByPlate = plateNumber;
        this.occupiedSince = LocalDateTime.now();
    }

    /** Restores a session written by the other desktop application. */
    public void restore(Status status, String plateNumber, LocalDateTime since) {
        this.status = status;
        this.occupiedByPlate = status == Status.OCCUPIED ? plateNumber : null;
        this.occupiedSince = status == Status.OCCUPIED ? since : null;
    }

    public void free() {
        this.status = Status.FREE;
        this.occupiedByPlate = null;
        this.occupiedSince = null;
    }

    @Override
    public int compareTo(ParkingSpace other) {
        return Double.compare(this.distanceFromEntrance, other.distanceFromEntrance);
    }

    public int getId()                      { return id; }
    public String getType()                 { return type; }
    public Status getStatus()               { return status; }
    public double getDistanceFromEntrance() { return distanceFromEntrance; }
    
    public String getOccupiedByPlate()      { return occupiedByPlate; }
    public LocalDateTime getOccupiedSince() { return occupiedSince; }

    public void setStatus(Status status)    { this.status = status; }

    public boolean isFree() {
        return status == Status.FREE;
    }

    @Override
    public String toString() {
        return String.format("[Space #%d] Type: %-5s | Status: %-12s | Distance: %.1fm",
                id, type, status, distanceFromEntrance);
    }
}
