package model;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Reservation with interval-based booking.
 *
 * DS Used: Interval overlap detection algorithm
 */
public class Reservation {

    private static int nextId = 1;

    private int id;
    private String plateNumber;
    private int spaceId;
    private int lotId;
    private LocalDateTime start;
    private LocalDateTime end;

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");

    public Reservation(String plateNumber, int spaceId, int lotId,
                       LocalDateTime start, LocalDateTime end) {
        this.id = nextId++;
        this.plateNumber = plateNumber;
        this.spaceId = spaceId;
        this.lotId = lotId;
        this.start = start;
        this.end = end;
    }

    /** Constructor used when loading from file (restores id) */
    public Reservation(int id, String plateNumber, int spaceId, int lotId,
                       LocalDateTime start, LocalDateTime end) {
        this(plateNumber, spaceId, lotId, start, end);
        this.id = id;
    }

    /**
     * Returns true if this reservation overlaps with the given [s, e] interval.
     * Logic: two intervals overlap unless one ends before the other starts.
     */
    public boolean overlaps(LocalDateTime s, LocalDateTime e) {
        return !end.isBefore(s) && !start.isAfter(e);
    }

    public int getId()             { return id; }
    public String getPlateNumber() { return plateNumber; }
    public int getSpaceId()        { return spaceId; }
    public int getLotId()          { return lotId; }
    public LocalDateTime getStart(){ return start; }
    public LocalDateTime getEnd()  { return end; }

    @Override
    public String toString() {
        return String.format("[Reservation #%d] Plate: %s | Space: %d | Lot: %d | %s -> %s",
                id, plateNumber, spaceId, lotId, start.format(FMT), end.format(FMT));
    }
}
