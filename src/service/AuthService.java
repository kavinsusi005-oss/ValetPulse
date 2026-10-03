package service;

import model.User;
import model.User.Role;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.Map;

/**
 * Handles registration and login.
 * Uses HashMap<String, User> for O(1) lookup by username.
 */
public class AuthService {

    // DS: HashMap — O(1) login lookup
    private Map<String, User> userStore = new HashMap<>();

    public AuthService() {
        // Default admin account
        register("admin", "admin123", Role.ADMIN, null);
    }

    public boolean register(String username, String password, Role role, String plate) {
        if (userStore.containsKey(username)) {
            System.out.println("  [!] Username already taken.");
            return false;
        }
        String hash = sha256(password);
        userStore.put(username, new User(username, hash, role, plate));
        System.out.println("  [✓] Registered: " + username + " (" + role + ")");
        return true;
    }

    public User login(String username, String password) {
        User user = userStore.get(username);   // O(1) HashMap lookup
        if (user != null && user.getPasswordHash().equals(sha256(password))) {
            System.out.println("  [✓] Welcome, " + username + "! Role: " + user.getRole());
            return user;
        }
        System.out.println("  [!] Invalid credentials.");
        return null;
    }

    public Map<String, User> getUserStore() { return userStore; }
    public void setUserStore(Map<String, User> store) { this.userStore = store; }

    private String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
