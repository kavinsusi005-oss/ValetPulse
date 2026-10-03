package model;

public class Vehicle {

    public enum VehicleType {
        CAR, BIKE
    }

    private String plateNumber;
    private VehicleType type;
    private String ownerUsername;

    public Vehicle(String plateNumber, VehicleType type, String ownerUsername) {
        this.plateNumber = plateNumber;
        this.type = type;
        this.ownerUsername = ownerUsername;
    }

    public String getPlateNumber()      { return plateNumber; }
    public VehicleType getType()        { return type; }
    public String getOwnerUsername()    { return ownerUsername; }

    @Override
    public String toString() {
        return "[Vehicle] Plate: " + plateNumber + " | Type: " + type + " | Owner: " + ownerUsername;
    }
}
