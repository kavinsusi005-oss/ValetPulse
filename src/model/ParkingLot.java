package model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ParkingLot {

    private int id;
    private String name;
    private String location;
    private List<ParkingSpace> spaces;
    
    // Stores hourly rate per vehicle type for this lot
    private Map<String, Double> ratesPerHour;

    public ParkingLot(int id, String name, String location) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.spaces = new ArrayList<>();
        this.ratesPerHour = new HashMap<>();
        
        // Default rates
        ratesPerHour.put("CAR", 40.0);
        ratesPerHour.put("BIKE", 20.0);
    }

    public void addSpace(ParkingSpace space) {
        spaces.add(space);
    }

    public double getRate(String vehicleType) {
        return ratesPerHour.getOrDefault(vehicleType.toUpperCase(), 30.0);
    }

    public List<ParkingSpace> getSpaces() { return spaces; }
    public int getId()                    { return id; }
    public String getName()               { return name; }
    public String getLocation()           { return location; }

    public int countFree() {
        int count = 0;
        for (ParkingSpace s : spaces) {
            if (s.isFree()) count++;
        }
        return count;
    }

    @Override
    public String toString() {
        return String.format("[Lot #%d] %s @ %s | Total: %d | Free: %d",
                id, name, location, spaces.size(), countFree());
    }
}
