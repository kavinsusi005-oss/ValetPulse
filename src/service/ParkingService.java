package service;

import model.ParkingLot;
import model.ParkingSpace;
import model.ParkingSpace.Status;
import model.ParkingSession;
import model.ParkingSite;
import model.Vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/**
 * Manages parking lots and space allocation.
 *
 * DS Used:
 *   - ArrayList<ParkingLot>          : list of all lots
 *   - PriorityQueue<ParkingSpace>    : min-heap — always assigns nearest free slot (O log n)
 */
public class ParkingService {

    // DS: ArrayList of lots
    private List<ParkingLot> lots = new ArrayList<>();

    // DS: Min-Heap (PriorityQueue) — ordered by distanceFromEntrance
    private PriorityQueue<ParkingSpace> availableSpaces = new PriorityQueue<>();

    private int nextLotId   = 1;
    private int nextSpaceId = 1;

    /** Builds the site capacity selected during the Captain's first-launch setup. */
    public void configureSite(ParkingSite site) {
        lots.clear();
        availableSpaces.clear();
        nextLotId = 1;
        nextSpaceId = 1;

        ParkingLot lot = addLot(site.getName(), site.getLocation());
        for (int i = 0; i < site.getCarSlots(); i++) {
            addSpace(lot.getId(), "CAR", 10.0 + (i * 5.0));
        }
        for (int i = 0; i < site.getBikeSlots(); i++) {
            addSpace(lot.getId(), "BIKE", 5.0 + (i * 4.0));
        }
    }

    /** Admin: add a new parking lot */
    public ParkingLot addLot(String name, String location) {
        ParkingLot lot = new ParkingLot(nextLotId++, name, location);
        lots.add(lot);
        System.out.println("  [✓] Lot added: " + lot);
        return lot;
    }

    /** Admin: add a space to an existing lot */
    public ParkingSpace addSpace(int lotId, String type, double distance) {
        ParkingLot lot = findLot(lotId);
        if (lot == null) {
            System.out.println("  [!] Lot #" + lotId + " not found.");
            return null;
        }
        ParkingSpace space = new ParkingSpace(nextSpaceId++, type.toUpperCase(), distance);
        lot.addSpace(space);
        availableSpaces.offer(space);   // insert into min-heap O(log n)
        System.out.println("  [✓] Space added: " + space);
        return space;
    }

    /**
     * Driver: assign nearest free space matching vehicle type.
     * PriorityQueue polls the space with smallest distanceFromEntrance.
     * Enforces the rule: A driver cannot assign more than 1 vehicle at a time.
     */
    public ParkingSpace assignSlot(Vehicle vehicle) {
        if (vehicle == null) return null;
        String plate = vehicle.getPlateNumber();

        // Enforce: A driver should not assign more than 1 vehicle at a time
        if (hasActiveSlot(plate)) {
            ParkingSpace active = getOccupiedSpaceByPlate(plate);
            System.out.println("  [!] Vehicle " + plate + " already occupies Space #" 
                + (active != null ? active.getId() : "N/A") + ". A driver cannot assign more than 1 vehicle at a time.");
            return null;
        }

        String needed = vehicle.getType().name();

        // Temporarily hold non-matching spaces so we can re-insert them
        List<ParkingSpace> skipped = new ArrayList<>();
        ParkingSpace assigned = null;

        while (!availableSpaces.isEmpty()) {
            ParkingSpace space = availableSpaces.poll();    // O(log n)
            if (space.isFree() && space.getType().equals(needed)) {
                assigned = space;
                break;
            }
            skipped.add(space);
        }

        // Re-insert skipped spaces back into heap
        availableSpaces.addAll(skipped);

        if (assigned != null) {
            assigned.occupy(vehicle.getPlateNumber());
            System.out.println("  [✓] Assigned: " + assigned);
        } else {
            System.out.println("  [!] No free " + needed + " space available.");
        }
        return assigned;
    }

    /** Checks whether a vehicle with this plate number is already occupying an active slot. */
    public boolean hasActiveSlot(String plateNumber) {
        return getOccupiedSpaceByPlate(plateNumber) != null;
    }

    /** Finds the occupied space for a given vehicle plate number, or null if none. */
    public ParkingSpace getOccupiedSpaceByPlate(String plateNumber) {
        if (plateNumber == null || plateNumber.isBlank()) return null;
        for (ParkingLot lot : lots) {
            for (ParkingSpace space : lot.getSpaces()) {
                if (space.getStatus() == Status.OCCUPIED && 
                    plateNumber.equalsIgnoreCase(space.getOccupiedByPlate())) {
                    return space;
                }
            }
        }
        return null;
    }

    /** 
     * Driver leaves slot -> Generates bill and frees the space
     */
    public model.Bill checkout(String plateNumber) {
        for (ParkingLot lot : lots) {
            for (ParkingSpace space : lot.getSpaces()) {
                if (space.getStatus() == Status.OCCUPIED && 
                    plateNumber.equalsIgnoreCase(space.getOccupiedByPlate())) {
                    
                    // Generate bill
                    double rate = lot.getRate(space.getType());
                    model.Bill bill = new model.Bill(
                        plateNumber, space.getId(), lot.getId(), lot.getName(), 
                        space.getType(), space.getOccupiedSince(), java.time.LocalDateTime.now(), rate
                    );
                    
                    // Free space
                    releaseSlot(space);
                    return bill;
                }
            }
        }
        return null;
    }

    /** Release a space back to the heap */
    public void releaseSlot(ParkingSpace space) {
        space.free();
        if (!availableSpaces.contains(space)) {
            availableSpaces.offer(space);   // O(log n)
        }
        System.out.println("  [✓] Released: " + space);
    }

    /** Restores an occupied space when a checkout is cancelled before payment. */
    public void rollbackCheckout(model.Bill bill) {
        ParkingSpace space = findSpace(bill.getSpaceId());
        if (space == null) return;
        availableSpaces.remove(space);
        space.restore(Status.OCCUPIED, bill.getPlateNumber(), bill.getCheckIn());
    }

    /**
     * Reconciles this process with the shared on-disk session snapshot. This
     * lets the Captain application see allocations made by the Driver app.
     */
    public void restoreParkingSessions(Map<Integer, ParkingSession> sessions) {
        for (ParkingLot lot : lots) {
            for (ParkingSpace space : lot.getSpaces()) {
                ParkingSession session = sessions.get(space.getId());
                if (session == null) {
                    space.restore(Status.FREE, null, null);
                } else {
                    space.restore(session.getStatus(), session.getPlateNumber(),
                            session.getOccupiedSince());
                }
            }
        }
        rebuildAvailableSpaces();
    }

    private void rebuildAvailableSpaces() {
        availableSpaces.clear();
        for (ParkingLot lot : lots) {
            for (ParkingSpace space : lot.getSpaces()) {
                if (space.isFree()) availableSpaces.offer(space);
            }
        }
    }

    /** Admin: mark a space as MAINTENANCE (removes from heap) */
    public void setMaintenance(int spaceId) {
        for (ParkingLot lot : lots) {
            for (ParkingSpace s : lot.getSpaces()) {
                if (s.getId() == spaceId) {
                    s.setStatus(Status.MAINTENANCE);
                    availableSpaces.remove(s);   // remove from heap
                    System.out.println("  [✓] Space #" + spaceId + " set to MAINTENANCE.");
                    return;
                }
            }
        }
        System.out.println("  [!] Space #" + spaceId + " not found.");
    }

    public void displayAllLots() {
        if (lots.isEmpty()) {
            System.out.println("  No lots added yet.");
            return;
        }
        for (ParkingLot lot : lots) {
            System.out.println("  " + lot);
            for (ParkingSpace s : lot.getSpaces()) {
                System.out.println("    " + s);
            }
        }
    }

    public ParkingLot findLot(int id) {
        for (ParkingLot lot : lots) {
            if (lot.getId() == id) return lot;
        }
        return null;
    }

    public ParkingSpace findSpace(int id) {
        for (ParkingLot lot : lots) {
            for (ParkingSpace s : lot.getSpaces()) {
                if (s.getId() == id) return s;
            }
        }
        return null;
    }

    public List<ParkingLot> getLots() { return lots; }
}
