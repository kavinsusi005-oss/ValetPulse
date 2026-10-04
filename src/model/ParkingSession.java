package model;

import java.time.LocalDateTime;

/**
 * Serializable snapshot of the live state of one parking space.  Both desktop
 * applications use this record to read and write the same active sessions.
 */
public class ParkingSession {
    private final int spaceId;
    private final ParkingSpace.Status status;
    private final String plateNumber;
    private final LocalDateTime occupiedSince;

    public ParkingSession(int spaceId, ParkingSpace.Status status,
                          String plateNumber, LocalDateTime occupiedSince) {
        this.spaceId = spaceId;
        this.status = status;
        this.plateNumber = plateNumber;
        this.occupiedSince = occupiedSince;
    }

    public int getSpaceId() { return spaceId; }
    public ParkingSpace.Status getStatus() { return status; }
    public String getPlateNumber() { return plateNumber; }
    public LocalDateTime getOccupiedSince() { return occupiedSince; }
}
