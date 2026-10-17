import db.DatabaseManager;
import server.ValetPulseServer;

/**
 * MainServer
 * Command-line entry point to launch the ValetPulse Mobile HTTP Server & API Gateway.
 */
public class MainServer {
    public static void main(String[] args) {
        int port = 8080;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (Exception ignored) {}
        }

        DatabaseManager db = new DatabaseManager();
        ValetPulseServer server = new ValetPulseServer(db);

        System.out.println("==================================================");
        System.out.println("  🅿 ValetPulse Mobile Cloud & Web Server");
        System.out.println("==================================================");
        boolean started = server.start(port);
        if (started) {
            String localIp = ValetPulseServer.getLocalIpAddress();
            System.out.println("  [✓] Local Wi-Fi Access : http://" + localIp + ":" + port + "/");
            System.out.println("  [✓] Local PC Access    : http://localhost:" + port + "/");
            System.out.println("  [✓] For Public Cloud   : Run 'ngrok http " + port + "'");
            System.out.println("--------------------------------------------------");
            System.out.println("  Server is active. Press Ctrl+C to terminate.");
        } else {
            System.err.println("  [!] Failed to bind server on port " + port);
        }
    }
}
