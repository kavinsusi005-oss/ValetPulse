import ui.ValetPulseGUI;

/**
 * ValetPulse — Smart Parking. Live Security.
 * Entry point: launches the Swing windowed GUI application.
 *
 * Data Structures & Algorithms:
 *   1. HashMap<String, User>        - AuthService (O(1) login lookup)
 *   2. PriorityQueue<ParkingSpace>  - ParkingService (Min-Heap nearest slot O(log n))
 *   3. ArrayList<ParkingLot>        - Dynamic lot/space/bill lists
 *   4. Stack<Reservation>           - ReservationService (LIFO undo O(1))
 *   5. Graph (Adjacency List)       - Lot navigation layout
 *   6. Dijkstra's Algorithm         - Shortest path navigation
 *   7. Interval Overlap Check       - IntervalChecker (prevent double-booking)
 *   8. Security Enforcement Engine  - Overstay radar, 2-Step OTP, Police dispatch
 *   9. File Database Persistence    - DatabaseManager (users, reservations, bills)
 */
public class Main {
    public static void main(String[] args) {
        ValetPulseGUI.launch();
    }
}

