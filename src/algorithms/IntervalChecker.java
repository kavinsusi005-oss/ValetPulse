package algorithms;

import model.Reservation;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Standalone utility to check if a time interval conflicts with existing reservations.
 *
 * Algorithm: For a given spaceId and time range [start, end], iterate through
 * all existing reservations and check for overlap using Reservation.overlaps().
 *
 * Time Complexity: O(n) where n = number of existing reservations
 */
public class IntervalChecker {

    /**
     * Returns true if the space is FREE (no conflicts) during [start, end].
     * Returns false if any existing reservation overlaps.
     */
    public static boolean isSpaceFree(int spaceId, LocalDateTime start, LocalDateTime end,
                                       List<Reservation> reservations) {
        for (Reservation r : reservations) {
            if (r.getSpaceId() == spaceId && r.overlaps(start, end)) {
                return false; // conflict found
            }
        }
        return true; // no conflicts
    }

    /**
     * Returns the conflicting reservation, or null if no conflict.
     */
    public static Reservation findConflict(int spaceId, LocalDateTime start, LocalDateTime end,
                                            List<Reservation> reservations) {
        for (Reservation r : reservations) {
            if (r.getSpaceId() == spaceId && r.overlaps(start, end)) {
                return r;
            }
        }
        return null;
    }
}
