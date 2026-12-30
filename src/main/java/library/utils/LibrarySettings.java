package main.java.library.utils;

import java.math.BigDecimal;

/**
 * Application defaults for circulation and fines; UIs should not own business
 * settings.
 */
public final class LibrarySettings {
    public static final int DEFAULT_MEMBER_LOAN_DAYS = 14;
    public static final int DEFAULT_STAFF_LOAN_DAYS = 28;
    public static final BigDecimal DEFAULT_FINE_RATE_PER_DAY = new BigDecimal("1.00");

    private LibrarySettings() {
        // Utility class.
    }
}