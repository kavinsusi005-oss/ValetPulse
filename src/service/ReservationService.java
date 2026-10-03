package service;

import model.ParkingSpace;
import model.Reservation;

import algorithms.IntervalChecker;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

/**
 * Manages reservations with:
 *   - ArrayList<Reservation>    : master list of all bookings
 *   - Stack<Reservation>        : undo stack — cancel last booking in O(1)
 *   - Interval overlap check    : IntervalChecker.isSpaceFree() to prevent double-booking
 */
public class ReservationService {

    // DS: ArrayList — stores all reservations
    private List<Reservation> reservations = new ArrayList<>();

    // DS: Stack — for undo (cancel last booking) in O(1)
    private Stack<Reservation> undoStack = new Stack<>();

    /**
     * Book a space if the time slot doesn't overlap with existing reservations.
     */
    public Reservation book(String plate, ParkingSpace space, int lotId,
                            LocalDateTime start, LocalDateTime end) {
        // Interval overlap check using IntervalChecker algorithm
        if (!IntervalChecker.isSpaceFree(space.getId(), start, end, reservations)) {
            Reservation conflict = IntervalChecker.findConflict(space.getId(), start, end, reservations);
            System.out.println("  [!] Space #" + space.getId() +
                    " is already booked during that time (" + conflict.getPlateNumber() + ").");
            return null;
        }

        Reservation res = new Reservation(plate, space.getId(), lotId, start, end);
        reservations.add(res);
        undoStack.push(res);    // push to undo stack
        System.out.println("  [✓] Booked: " + res);
        return res;
    }

    /**
     * Undo the last booking (Stack pop — O(1)).
     * Also frees the space so it re-enters the PriorityQueue.
     */
    public Reservation undoLastBooking(ParkingService parkingService) {
        if (undoStack.isEmpty()) {
            System.out.println("  [!] Nothing to undo.");
            return null;
        }
        Reservation last = undoStack.pop();
        reservations.remove(last);

        // Free the space back into the heap
        ParkingSpace space = parkingService.findSpace(last.getSpaceId());
        if (space != null) parkingService.releaseSlot(space);

        System.out.println("  [✓] Cancelled: " + last);
        return last;
    }

    /** View reservations for a specific plate number */
    public void viewByPlate(String plate) {
        boolean found = false;
        for (Reservation r : reservations) {
            if (r.getPlateNumber().equalsIgnoreCase(plate)) {
                System.out.println("  " + r);
                found = true;
            }
        }
        if (!found) System.out.println("  No reservations found for plate: " + plate);
    }

    /** Admin: view all reservations */
    public void viewAll() {
        if (reservations.isEmpty()) {
            System.out.println("  No reservations yet.");
            return;
        }
        for (Reservation r : reservations) {
            System.out.println("  " + r);
        }
    }

    public List<Reservation> getReservations()   { return reservations; }
    public List<Reservation> getAllReservations() { return reservations; }

    /** GUI convenience: undo without needing ParkingService reference */
    public Reservation undoLastReservation() {
        if (undoStack.isEmpty()) return null;
        Reservation last = undoStack.pop();
        reservations.remove(last);
        System.out.println("  [OK] Cancelled: " + last);
        return last;
    }

    public void setReservations(List<Reservation> list) {
        this.reservations = list;
        this.undoStack.clear();
        for (Reservation r : list) this.undoStack.push(r);
    }
}
