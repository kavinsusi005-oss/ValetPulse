package model;

/** Configuration supplied by a mall or parking-complex administrator. */
public class ParkingSite {
    private final String name;
    private final String location;
    private final String adminName;
    private final String adminPhone;
    private final int carSlots;
    private final int bikeSlots;

    public ParkingSite(String name, String location, String adminName, String adminPhone,
                       int carSlots, int bikeSlots) {
        this.name = name;
        this.location = location;
        this.adminName = adminName;
        this.adminPhone = adminPhone;
        this.carSlots = carSlots;
        this.bikeSlots = bikeSlots;
    }

    public String getName() { return name; }
    public String getLocation() { return location; }
    public String getAdminName() { return adminName; }
    public String getAdminPhone() { return adminPhone; }
    public int getCarSlots() { return carSlots; }
    public int getBikeSlots() { return bikeSlots; }

    @Override
    public String toString() {
        return name + " — " + location;
    }
}
