package com.iitrack.service;

import com.iitrack.model.User;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.HexFormat;

public final class AuthService {
    private AuthService() {}

    public static User createUser(String id, String name, String email, String password, LocalDate joined) {
        byte[] saltBytes = new byte[16];
        new SecureRandom().nextBytes(saltBytes);
        String salt = HexFormat.of().formatHex(saltBytes);
        return new User(id, name, email.toLowerCase(), salt, hash(password, salt), joined);
    }

    public static boolean passwordMatches(User user, String password) {
        return MessageDigest.isEqual(
                user.getPasswordHash().getBytes(StandardCharsets.UTF_8),
                hash(password, user.getSalt()).getBytes(StandardCharsets.UTF_8));
    }

    public static void changePassword(User user, String password) {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        String salt = HexFormat.of().formatHex(bytes);
        user.setCredentials(salt, hash(password, salt));
    }

    public static boolean validPassword(String password) {
        return password != null && password.length() >= 8
                && password.chars().anyMatch(Character::isLetter)
                && password.chars().anyMatch(Character::isDigit);
    }

    private static String hash(String password, String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest((salt + ":" + password)
                    .getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
