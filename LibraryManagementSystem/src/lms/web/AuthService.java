package lms.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import lms.db.Store;
import lms.ds.HashTable;

/**
 * The librarian account and login sessions. The librarian is the only user of Nexora.
 * DSA TOPIC: HASHING again. The account and the session tokens are looked up in our
 * own HashTable (O(1)). Passwords are never stored in plain text: we keep a random
 * salt and the SHA-256 hash of salt + password, and save them in the SQLite database.
 */
public class AuthService {
    public static final String DEFAULT_EMAIL = "librarian@library.edu";
    public static final String DEFAULT_NAME = "Head Librarian";
    public static final String DEFAULT_PASSWORD = "librarian123";

    public static class User {
        final String email;
        final String salt;
        final String passwordHash;
        public final String displayName;

        User(String email, String salt, String passwordHash, String displayName) {
            this.email = email;
            this.salt = salt;
            this.passwordHash = passwordHash;
            this.displayName = displayName;
        }

        public String getEmail() { return email; }
    }

    private final Store store;
    private final HashTable<User> users = new HashTable<>();       // email -> User
    private final HashTable<User> sessions = new HashTable<>();    // token -> User
    private final SecureRandom random = new SecureRandom();

    /** Loads the librarian from the database. On the first run the demo account is created and saved. */
    public AuthService(Store store) {
        this.store = store;
        String[] row = store.loadLibrarian();
        if (row == null) {
            String salt = randomHex(8);
            row = new String[] {DEFAULT_EMAIL, DEFAULT_NAME, salt, hash(salt, DEFAULT_PASSWORD)};
            store.saveLibrarian(row[0], row[1], row[2], row[3]);
        }
        users.put(normalize(row[0]), new User(normalize(row[0]), row[2], row[3], row[1]));
    }

    public static String normalize(String email) { return email == null ? "" : email.trim().toLowerCase(); }

    /** Returns the user when the credentials are right, otherwise null. */
    public User login(String email, String password) {
        User u = users.get(normalize(email));
        if (u == null || password == null) return null;
        return u.passwordHash.equals(hash(u.salt, password)) ? u : null;
    }

    public String createSession(User u) {
        String token = randomHex(16);
        sessions.put(token, u);
        return token;
    }

    public User getSession(String token) { return token == null ? null : sessions.get(token); }

    public void endSession(String token) { if (token != null) sessions.remove(token); }

    // ------------------------------------------------------------ helpers
    private String randomHex(int bytes) {
        byte[] b = new byte[bytes];
        random.nextBytes(b);
        return toHex(b);
    }

    private static String hash(String salt, String password) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return toHex(md.digest((salt + password).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String toHex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
