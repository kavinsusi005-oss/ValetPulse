package server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import db.DatabaseManager;
import model.*;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * ValetPulseServer
 * Embedded HTTP Server & Mobile REST API Gateway.
 * Allows drivers to book and pay for slots from their smartphones (via local Wi-Fi or public ngrok URL).
 * Automatically synchronizes with Captain Console through DatabaseManager.
 */
public class ValetPulseServer {

    private static final int DEFAULT_PORT = 8080;
    private final DatabaseManager db;
    private HttpServer server;
    private int port;
    private boolean isRunning = false;

    public ValetPulseServer(DatabaseManager db) {
        this.db = db;
        this.port = DEFAULT_PORT;
    }

    public synchronized boolean start(int port) {
        if (isRunning) return true;
        this.port = port;
        try {
            server = HttpServer.create(new InetSocketAddress(port), 0);

            // Web App & PWA Assets
            server.createContext("/", new StaticFileHandler());
            server.createContext("/manifest.json", new ManifestHandler());
            server.createContext("/service-worker.js", new ServiceWorkerHandler());

            // REST APIs
            server.createContext("/api/site", new SiteApiHandler());
            server.createContext("/api/slots", new SlotsApiHandler());
            server.createContext("/api/book", new BookApiHandler());
            server.createContext("/api/checkout", new CheckoutApiHandler());
            server.createContext("/api/status", new StatusApiHandler());
            server.createContext("/api/otp", new OtpApiHandler());

            server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
            server.start();
            isRunning = true;
            System.out.println("  [✓] ValetPulse Mobile Server running at http://localhost:" + port);
            return true;
        } catch (IOException e) {
            System.out.println("  [!] Error starting ValetPulse Mobile Server: " + e.getMessage());
            return false;
        }
    }

    public synchronized void stop() {
        if (!isRunning || server == null) return;
        server.stop(1);
        isRunning = false;
        System.out.println("  [✓] ValetPulse Mobile Server stopped.");
    }

    public boolean isRunning() { return isRunning; }
    public int getPort() { return port; }

    public static String getLocalIpAddress() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces.hasMoreElements()) {
                NetworkInterface iface = interfaces.nextElement();
                if (iface.isLoopback() || !iface.isUp()) continue;

                Enumeration<InetAddress> addresses = iface.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress()) {
                        String ip = addr.getHostAddress();
                        if (!ip.startsWith("169.254") && !ip.startsWith("192.168.56.")) {
                            return ip;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return "127.0.0.1";
    }

    // ─────────────────────── API HANDLERS ───────────────────────

    private void addCorsHeaders(HttpExchange ex) {
        ex.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        ex.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        ex.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private void sendJson(HttpExchange ex, int statusCode, String json) throws IOException {
        addCorsHeaders(ex);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    /** GET /api/site */
    private class SiteApiHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                addCorsHeaders(ex);
                ex.sendResponseHeaders(204, -1);
                return;
            }
            ParkingSite site = db.loadParkingSite();
            if (site == null) {
                sendJson(ex, 404, "{\"error\":\"Parking site not configured yet.\"}");
                return;
            }
            String json = String.format(Locale.US,
                "{\"name\":\"%s\",\"location\":\"%s\",\"adminName\":\"%s\",\"adminPhone\":\"%s\",\"carSlots\":%d,\"bikeSlots\":%d,\"totalSlots\":%d}",
                escapeJson(site.getName()), escapeJson(site.getLocation()),
                escapeJson(site.getAdminName()), escapeJson(site.getAdminPhone()),
                site.getCarSlots(), site.getBikeSlots(), site.getCarSlots() + site.getBikeSlots()
            );
            sendJson(ex, 200, json);
        }
    }

    /** GET /api/slots */
    private class SlotsApiHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                addCorsHeaders(ex);
                ex.sendResponseHeaders(204, -1);
                return;
            }
            ParkingSite site = db.loadParkingSite();
            Map<Integer, ParkingSession> sessions = db.loadParkingSessions();
            Map<String, User> users = db.loadUsers();

            int carSlots = site != null ? site.getCarSlots() : 20;
            int bikeSlots = site != null ? site.getBikeSlots() : 20;

            StringBuilder sb = new StringBuilder();
            sb.append("[");
            boolean first = true;

            int total = carSlots + bikeSlots;
            for (int id = 1; id <= total; id++) {
                if (!first) sb.append(",");
                first = false;

                String type = id <= carSlots ? "CAR" : "BIKE";
                double rate = id <= carSlots ? 40.0 : 20.0;
                double dist = 10.0 + (id * 3.5);

                // Slot code like A1..A10, B1..B10, C1..C10, D1..D10
                char rowChar = (char) ('A' + ((id - 1) / 10));
                int colNum = ((id - 1) % 10) + 1;
                String label = "" + rowChar + colNum;

                ParkingSession sess = sessions.get(id);
                boolean occupied = sess != null && sess.getStatus() == ParkingSpace.Status.OCCUPIED && sess.getPlateNumber() != null;
                String plate = occupied ? sess.getPlateNumber() : "";
                String sinceStr = (occupied && sess.getOccupiedSince() != null) ? sess.getOccupiedSince().toString() : "";

                String driverName = "";
                if (occupied && !plate.isEmpty()) {
                    for (User u : users.values()) {
                        if (plate.equalsIgnoreCase(u.getVehiclePlate())) {
                            driverName = u.getUsername();
                            break;
                        }
                    }
                    if (driverName.isEmpty()) driverName = "Driver " + plate;
                }

                sb.append(String.format(Locale.US,
                    "{\"id\":%d,\"label\":\"%s\",\"type\":\"%s\",\"rate\":%.2f,\"distance\":%.1f,\"status\":\"%s\",\"plate\":\"%s\",\"driver\":\"%s\",\"since\":\"%s\"}",
                    id, label, type, rate, dist, occupied ? "OCCUPIED" : "FREE",
                    escapeJson(plate), escapeJson(driverName), escapeJson(sinceStr)
                ));
            }

            sb.append("]");
            sendJson(ex, 200, sb.toString());
        }
    }

    /** POST /api/book */
    private class BookApiHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                addCorsHeaders(ex);
                ex.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(ex.getRequestMethod())) {
                sendJson(ex, 405, "{\"error\":\"Method Not Allowed\"}");
                return;
            }

            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> params = parseJsonOrForm(body);

            String plate = params.get("plate");
            String driver = params.get("driver");
            String phone = params.get("phone");
            String spaceIdStr = params.get("spaceId");
            String vehicleType = params.get("type");
            String paymentMethod = params.get("paymentMethod");

            if (plate == null || plate.isBlank()) {
                sendJson(ex, 400, "{\"error\":\"Vehicle plate number is required.\"}");
                return;
            }
            plate = plate.trim().toUpperCase();
            if (driver == null || driver.isBlank()) driver = "Mobile Driver (" + plate + ")";
            if (phone == null || phone.isBlank()) phone = "+91-9876543210";
            if (vehicleType == null || vehicleType.isBlank()) vehicleType = "CAR";
            if (paymentMethod == null || paymentMethod.isBlank()) paymentMethod = "UPI / Scan & Pay";

            ParkingSite site = db.loadParkingSite();
            int carSlots = site != null ? site.getCarSlots() : 20;
            int bikeSlots = site != null ? site.getBikeSlots() : 20;

            int spaceId = 1;
            try {
                if (spaceIdStr != null && !spaceIdStr.isBlank()) {
                    spaceId = Integer.parseInt(spaceIdStr.trim());
                }
            } catch (Exception ignored) {}

            // Save/Update user in DatabaseManager
            Map<String, User> users = db.loadUsers();
            User existing = null;
            for (User u : users.values()) {
                if (plate.equalsIgnoreCase(u.getVehiclePlate())) {
                    existing = u;
                    break;
                }
            }
            if (existing == null) {
                User newUser = new User(driver, "MOBILE_AUTH", User.Role.DRIVER, plate, phone);
                users.put(driver, newUser);
                db.saveUsers(users);
            } else {
                existing.setPhoneNumber(phone);
                db.saveUsers(users);
            }

            // Update Parking Session (Slot Occupancy) in DatabaseManager
            Map<Integer, ParkingSession> sessions = db.loadParkingSessions();

            // Constraint: A driver cannot assign more than 1 vehicle at a time
            for (ParkingSession ps : sessions.values()) {
                if (ps.getStatus() == ParkingSpace.Status.OCCUPIED && plate.equalsIgnoreCase(ps.getPlateNumber())) {
                    sendJson(ex, 400, "{\"success\":false,\"error\":\"Vehicle " + escapeJson(plate) + " already occupies active Space #" + ps.getSpaceId() + ". A driver cannot assign more than 1 vehicle at a time. Please checkout before booking another slot.\"}");
                    return;
                }
            }
            LocalDateTime checkIn = LocalDateTime.now();
            sessions.put(spaceId, new ParkingSession(spaceId, ParkingSpace.Status.OCCUPIED, plate, checkIn));

            // Create temporary ParkingLot list to persist to parking_sessions.txt
            List<ParkingLot> tempLots = new ArrayList<>();
            ParkingLot lot = new ParkingLot(1, site != null ? site.getName() : "Central Mall", "Bay 1");
            int total = carSlots + bikeSlots;
            for (int i = 1; i <= total; i++) {
                String sType = i <= carSlots ? "CAR" : "BIKE";
                ParkingSpace s = new ParkingSpace(i, sType, 10.0 + (i * 3.5));
                ParkingSession ps = sessions.get(i);
                if (ps != null && ps.getStatus() == ParkingSpace.Status.OCCUPIED && ps.getPlateNumber() != null) {
                    s.restore(ParkingSpace.Status.OCCUPIED, ps.getPlateNumber(), ps.getOccupiedSince());
                } else {
                    s.restore(ParkingSpace.Status.FREE, null, null);
                }
                lot.addSpace(s);
            }
            tempLots.add(lot);
            db.saveParkingSessions(tempLots);

            // Create and persist Bill in DatabaseManager
            double rate = vehicleType.equalsIgnoreCase("CAR") ? 40.0 : 20.0;
            List<Bill> bills = db.loadBills();
            int nextBillId = bills.size() + 1;
            String txnId = "TXN" + (10000000 + new Random().nextInt(90000000));
            String gatePass = "EXIT-PASS-VP-" + String.format("%04d", nextBillId) + "-OK";

            Bill bill = new Bill(nextBillId, plate, spaceId, 1,
                    site != null ? site.getName() : "Central Mall",
                    vehicleType, checkIn, checkIn.plusHours(1),
                    rate, "PAID", paymentMethod, txnId);

            bills.add(bill);
            db.saveBills(bills);

            char rowChar = (char) ('A' + ((spaceId - 1) / 10));
            int colNum = ((spaceId - 1) % 10) + 1;
            String label = "" + rowChar + colNum;

            String respJson = String.format(Locale.US,
                "{\"success\":true,\"billId\":%d,\"plate\":\"%s\",\"driver\":\"%s\",\"phone\":\"%s\",\"spaceId\":%d,\"label\":\"%s\",\"rate\":%.2f,\"txnId\":\"%s\",\"gatePass\":\"%s\",\"message\":\"Slot %s successfully booked and verified via Mobile!\"}",
                nextBillId, escapeJson(plate), escapeJson(driver), escapeJson(phone),
                spaceId, label, rate, txnId, gatePass, label
            );

            System.out.println("  [📱 Mobile Booking] Plate: " + plate + " booked Slot " + label + " (" + vehicleType + ") | Txn: " + txnId);
            sendJson(ex, 200, respJson);
        }
    }

    /** POST /api/checkout */
    private class CheckoutApiHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                addCorsHeaders(ex);
                ex.sendResponseHeaders(204, -1);
                return;
            }
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> params = parseJsonOrForm(body);
            String plate = params.get("plate");
            if (plate == null || plate.isBlank()) {
                sendJson(ex, 400, "{\"error\":\"Plate required\"}");
                return;
            }
            plate = plate.trim().toUpperCase();

            Map<Integer, ParkingSession> sessions = db.loadParkingSessions();
            Integer freedSpaceId = null;
            for (Map.Entry<Integer, ParkingSession> e : sessions.entrySet()) {
                if (plate.equalsIgnoreCase(e.getValue().getPlateNumber())) {
                    freedSpaceId = e.getKey();
                    break;
                }
            }

            if (freedSpaceId != null) {
                sessions.remove(freedSpaceId);
                ParkingSite site = db.loadParkingSite();
                int carSlots = site != null ? site.getCarSlots() : 20;
                int bikeSlots = site != null ? site.getBikeSlots() : 20;

                List<ParkingLot> tempLots = new ArrayList<>();
                ParkingLot lot = new ParkingLot(1, site != null ? site.getName() : "Central Mall", "Bay 1");
                for (int i = 1; i <= (carSlots + bikeSlots); i++) {
                    String sType = i <= carSlots ? "CAR" : "BIKE";
                    ParkingSpace s = new ParkingSpace(i, sType, 10.0 + (i * 3.5));
                    ParkingSession ps = sessions.get(i);
                    if (ps != null && ps.getStatus() == ParkingSpace.Status.OCCUPIED && ps.getPlateNumber() != null) {
                        s.restore(ParkingSpace.Status.OCCUPIED, ps.getPlateNumber(), ps.getOccupiedSince());
                    } else {
                        s.restore(ParkingSpace.Status.FREE, null, null);
                    }
                    lot.addSpace(s);
                }
                tempLots.add(lot);
                db.saveParkingSessions(tempLots);
                sendJson(ex, 200, "{\"success\":true,\"message\":\"Slot freed.\"}");
            } else {
                sendJson(ex, 404, "{\"error\":\"Active session not found for plate " + plate + "\"}");
            }
        }
    }

    /** GET /api/status */
    private class StatusApiHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            sendJson(ex, 200, "{\"status\":\"ONLINE\",\"version\":\"ValetPulse 2.0 Mobile Gateway\",\"serverTime\":\"" + LocalDateTime.now() + "\"}");
        }
    }

    /** GET /api/otp?plate=... OR POST /api/otp (verify) */
    private class OtpApiHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
                addCorsHeaders(ex);
                ex.sendResponseHeaders(204, -1);
                return;
            }

            if ("GET".equalsIgnoreCase(ex.getRequestMethod())) {
                String query = ex.getRequestURI().getQuery();
                String plate = null;
                if (query != null) {
                    for (String param : query.split("&")) {
                        String[] pair = param.split("=", 2);
                        if (pair.length == 2 && "plate".equalsIgnoreCase(pair[0])) {
                            try {
                                plate = URLDecoder.decode(pair[1], StandardCharsets.UTF_8).trim().toUpperCase();
                            } catch (Exception ignored) {}
                        }
                    }
                }

                if (plate == null || plate.isBlank()) {
                    sendJson(ex, 400, "{\"error\":\"Plate number query parameter required\"}");
                    return;
                }

                DatabaseManager.OtpChallenge challenge = db.getOtpForPlate(plate);
                if (challenge != null) {
                    boolean isPending = "PENDING".equalsIgnoreCase(challenge.getStatus());
                    boolean isVerified = "VERIFIED".equalsIgnoreCase(challenge.getStatus());
                    String json = String.format(Locale.US,
                        "{\"plate\":\"%s\",\"hasPending\":%b,\"status\":\"%s\",\"otpCode\":\"%s\",\"driver\":\"%s\",\"message\":\"%s\"}",
                        escapeJson(challenge.getPlateNumber()),
                        isPending,
                        escapeJson(challenge.getStatus()),
                        isPending ? escapeJson(challenge.getOtpCode()) : "",
                        escapeJson(challenge.getDriverUsername()),
                        isPending ? "Security Captain requested 2-step verification. Present this code to the captain."
                                  : (isVerified ? "✅ Identity successfully verified by Security Captain." : "")
                    );
                    sendJson(ex, 200, json);
                } else {
                    sendJson(ex, 200, "{\"plate\":\"" + escapeJson(plate) + "\",\"hasPending\":false,\"status\":\"NONE\"}");
                }
            } else if ("POST".equalsIgnoreCase(ex.getRequestMethod())) {
                String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                Map<String, String> params = parseJsonOrForm(body);
                String plate = params.get("plate");
                String enteredOtp = params.get("otp");
                if (plate == null || enteredOtp == null) {
                    sendJson(ex, 400, "{\"error\":\"plate and otp required\"}");
                    return;
                }
                boolean ok = db.verifyOtp(plate, enteredOtp);
                if (ok) {
                    sendJson(ex, 200, "{\"success\":true,\"message\":\"Verification successful! Driver confirmed safe.\"}");
                } else {
                    sendJson(ex, 400, "{\"success\":false,\"message\":\"Incorrect OTP. Verification failed.\"}");
                }
            } else {
                sendJson(ex, 405, "{\"error\":\"Method Not Allowed\"}");
            }
        }
    }

    /** GET /manifest.json (PWA install manifest) */
    private class ManifestHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            String manifest = "{\n" +
                "  \"name\": \"ValetPulse Smart Parking\",\n" +
                "  \"short_name\": \"ValetPulse\",\n" +
                "  \"start_url\": \"/\",\n" +
                "  \"display\": \"standalone\",\n" +
                "  \"background_color\": \"#0F172A\",\n" +
                "  \"theme_color\": \"#D90429\",\n" +
                "  \"orientation\": \"portrait\",\n" +
                "  \"description\": \"Real-Time Cinema-Style Parking Slot Booking & Live Gate Pass\",\n" +
                "  \"icons\": [\n" +
                "    {\n" +
                "      \"src\": \"https://img.icons8.com/color/192/parking.png\",\n" +
                "      \"sizes\": \"192x192\",\n" +
                "      \"type\": \"image/png\"\n" +
                "    },\n" +
                "    {\n" +
                "      \"src\": \"https://img.icons8.com/color/512/parking.png\",\n" +
                "      \"sizes\": \"512x512\",\n" +
                "      \"type\": \"image/png\"\n" +
                "    }\n" +
                "  ]\n" +
                "}";
            ex.getResponseHeaders().set("Content-Type", "application/manifest+json; charset=UTF-8");
            byte[] b = manifest.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(b); }
        }
    }

    /** GET /service-worker.js */
    private class ServiceWorkerHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            String sw = "self.addEventListener('install', (e) => self.skipWaiting());\n" +
                        "self.addEventListener('activate', (e) => clients.claim());\n" +
                        "self.addEventListener('fetch', (e) => e.respondWith(fetch(e.request).catch(() => new Response('Offline'))));";
            ex.getResponseHeaders().set("Content-Type", "application/javascript; charset=UTF-8");
            byte[] b = sw.getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(b); }
        }
    }

    /** Static File Handler for Root / (Serves ValetPulse_App.html) */
    private class StaticFileHandler implements HttpHandler {
        @Override public void handle(HttpExchange ex) throws IOException {
            Path htmlPath = Path.of("ValetPulse_App.html");
            if (!Files.exists(htmlPath)) {
                String notFound = "<h1>ValetPulse_App.html not found on server</h1>";
                ex.sendResponseHeaders(404, notFound.length());
                try (OutputStream os = ex.getResponseBody()) { os.write(notFound.getBytes()); }
                return;
            }

            byte[] bytes = Files.readAllBytes(htmlPath);
            addCorsHeaders(ex);
            ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            ex.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "");
    }

    private static Map<String, String> parseJsonOrForm(String body) {
        Map<String, String> map = new HashMap<>();
        if (body == null || body.isBlank()) return map;

        body = body.trim();
        if (body.startsWith("{") && body.endsWith("}")) {
            // Simple JSON parser
            String inner = body.substring(1, body.length() - 1);
            String[] pairs = inner.split(",");
            for (String p : pairs) {
                String[] kv = p.split(":", 2);
                if (kv.length == 2) {
                    String k = kv[0].trim().replace("\"", "");
                    String v = kv[1].trim().replace("\"", "");
                    map.put(k, v);
                }
            }
        } else {
            // Form URL-encoded
            String[] pairs = body.split("&");
            for (String p : pairs) {
                String[] kv = p.split("=", 2);
                if (kv.length == 2) {
                    try {
                        String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
                        String v = URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
                        map.put(k, v);
                    } catch (Exception ignored) {}
                }
            }
        }
        return map;
    }
}
