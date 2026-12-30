package com.eliteproperties.security;

import com.eliteproperties.entity.User;
import java.time.Instant;

public final class AccountPolicy {
    private AccountPolicy() {}

    /** Returns the reason an account may not sign in, or null when it may. */
    public static String denial(User u) {
        return switch (u.getStatus()) {
            case "banned" -> "This account has been banned.";
            case "deleted" -> "This account is no longer available.";
            case "suspended" -> u.getSuspendedUntil() != null && u.getSuspendedUntil().isBefore(Instant.now())
                    ? null : "This account is suspended.";
            default -> null;
        };
    }
}
