package com.grandstay;

import org.bson.Document;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class AdminService {

    private static final long SESSION_TIME = 30 * 60 * 1000;

    private final Map<String, Object[]> sessions = new HashMap<>();

    public static String hashPassword(String password, String salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(),
                    Base64.getDecoder().decode(salt), 100000, 256);
            try {
                byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                        .generateSecret(spec).getEncoded();
                return Base64.getEncoder().encodeToString(hash);
            } finally {
                spec.clearPassword();
            }
        } catch (Exception e) {
            throw new RuntimeException("Password hashing failed");
        }
    }

    public static String newSalt() {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt);
    }

    public boolean verifyAdmin(String username, String password) {
        Document admin = DBConnection.admins().find(new Document("username", username)).first();

        if (admin == null || password == null) {
            return false;
        }

        String salt = admin.getString("salt");
        String storedHash = admin.getString("passwordHash");
        if (salt == null || storedHash == null) {
            return false;
        }

        try {
            String hash = hashPassword(password, salt);
            return MessageDigest.isEqual(
                    Base64.getDecoder().decode(hash),
                    Base64.getDecoder().decode(storedHash));
        } catch (RuntimeException e) {
            return false;
        }
    }

    public synchronized String createSession(String username) {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        String id = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        sessions.put(id, new Object[] { username, System.currentTimeMillis() + SESSION_TIME });

        return id;
    }

    public synchronized String getUsername(String id) {
        if (id == null || !sessions.containsKey(id)) {
            return null;
        }

        Object[] session = sessions.get(id);

        if (System.currentTimeMillis() > (long) session[1]) {
            sessions.remove(id);
            return null;
        }

        session[1] = System.currentTimeMillis() + SESSION_TIME;

        return (String) session[0];
    }

    public synchronized void removeSession(String id) {
        sessions.remove(id);
    }
}
