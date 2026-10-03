# 🅿 ValetPulse — Smart Parking & Live Security

> **Two-Sided Smart Parking System & Real-Time Security Enforcement Engine**  
> *Built with Java 25, Data Structures & Algorithms, Swing GUI, and Modern Multi-Theme Web Architecture.*

---

## 🌟 Overview

**ValetPulse** is an intelligent, dual-portal parking management and security enforcement application designed to streamline vehicle slot assignment while providing automated security controls against unauthorized overstays.

The app features **two distinct interfaces**:
1. **Side 1 — Driver / Customer Portal**: Enables drivers to view real-time parking slot availability, perform instant nearest-slot allocation via PriorityQueue Min-Heap, receive Dijkstra shortest-path turn-by-turn navigation inside the lot, complete online billing via UPI Scan & Pay / Cards, and generate QR exit gate passes.
2. **Side 2 — Admin & Security Control Center**: Empowers parking operators and security personnel to monitor parking lots live, maintain customer directory contacts, run automated Overstay Radars, execute 2-Step OTP driver verification, and trigger automated emergency police dispatch (Helpline 112).

---

## ✨ Key Features

- 🎟 **Theatre-Style Seat Booking & Quick Assign**: Order slots by vehicle type (CAR, BIKE) with real-time distance sorting.
- ⚡ **Min-Heap Slot Allocation ($O(\log n)$)**: Uses Java `PriorityQueue` to automatically allocate the closest available slot relative to the entrance gate.
- 🗺 **In-Lot Shortest Path Navigation (Dijkstra Algorithm)**: Computes optimal driving routes from the main entrance to assigned spaces across parking junctions.
- 💳 **Billing & UPI Scan & Pay Gateway**: Automatic hourly rate calculation (CAR: ₹40/hr, BIKE: ₹20/hr) with GPay/PhonePe UPI URI generation, payment status tracking, and unique exit barrier Gate Pass codes.
- ↩ **Undo Stack Booking Cancellation ($O(1)$)**: LIFO stack algorithm allowing drivers to cancel their last booking instantaneously.
- 📡 **Live Security & Overstay Radar**: Automatic detection of vehicles exceeding reserved slot duration or 2-hour quick-assign threshold.
- 🔑 **2-Step Driver Emergency Verification**: 6-digit OTP challenge sent to driver phone number for overstay verification.
- 🚨 **Automated Police Dispatch (112)**: Direct security escalation for unverified or suspicious overstay incidents.
- 🎨 **Multi-Theme UI Engine**: Choose between **Crimson Red**, **Cyber Midnight**, **Royal Emerald**, and **Oceanic Sapphire** themes.

---

## 🛠 Data Structures & Algorithms Used

| Data Structure / Algorithm | Location in Code | Purpose | Time Complexity |
|---|---|---|---|
| **HashMap** | `AuthService.java`, `SecurityService.java` | $O(1)$ User login, credential lookup & incident registry | $O(1)$ |
| **PriorityQueue (Min-Heap)** | `ParkingService.java` | Nearest space allocation based on entrance distance | $O(\log n)$ |
| **Graph (Adjacency List)** | `Graph.java` | Modeling parking lot junctions, lanes, and space nodes | $O(V + E)$ |
| **Dijkstra's Algorithm** | `Dijkstra.java` | Calculating shortest path from entrance to space | $O((V + E) \log V)$ |
| **Stack (LIFO)** | `ReservationService.java` | Undo last reservation functionality | $O(1)$ |
| **Interval Overlap Check** | `IntervalChecker.java` | Time-slot collision detection to prevent double-booking | $O(k)$ |
| **ArrayList** | Service & Model layers | Dynamic collections of lots, spaces, bills, and users | $O(1)$ access |
| **File Persistence DB** | `DatabaseManager.java` | Disk persistence for users, reservations, and bills | $O(n)$ |

---

## 🚀 Download & How to Run

### Option 1: Standalone Windows App (`ValetPulse.exe`) — Recommended
1. Download **`ValetPulse_Windows_App.zip`** from the [Releases page](../../releases).
2. Extract the ZIP file.
3. Double-click **`ValetPulse.exe`** to launch the native desktop application. *(No Java installation required!)*

### Option 2: Runnable JAR File
If you have Java 17+ installed on your machine:
```bash
java -jar ValetPulse.jar
```

### Option 3: Browser Web UI
Open **`ValetPulse_App.html`** in any modern web browser (Chrome, Edge, Firefox, Safari) for the interactive web portal experience.

### Option 4: Run from Batch Script
Double-click `LAUNCH_ValetPulse.bat` to launch both the Web Portal and Backend Console concurrently.

---

## 💻 Compiling from Source

To compile the Java backend and Swing GUI from source using JDK 25 / 17+:

```powershell
# Compile all source files into the out/ directory
javac -d out src/Main.java src/model/*.java src/service/*.java src/algorithms/*.java src/db/*.java src/ui/*.java

# Run the compiled application
java -cp out Main
```

---

## 📂 Project Structure

```
smart-parking/
├── src/
│   ├── Main.java               # Main entry point
│   ├── model/                  # Data Models (User, Vehicle, ParkingSpace, ParkingLot, Reservation, Bill)
│   ├── service/                # Business Services (Auth, Parking, Reservation, Billing, Security)
│   ├── algorithms/             # DS & Algos (Graph, Dijkstra, IntervalChecker)
│   ├── db/                     # Data Persistence (DatabaseManager)
│   └── ui/                     # User Interfaces (ValetPulseGUI Swing app, ConsoleUI)
├── ValetPulse_App.html         # Interactive Multi-Theme Web UI
├── LAUNCH_ValetPulse.bat       # One-click Windows launch script
├── MANIFEST.MF                 # Jar Manifest
├── ValetPulse.jar              # Runnable JAR package
└── README.md                   # System documentation
```

---

## 📄 License

This project is open-source and available under the [MIT License](LICENSE).
