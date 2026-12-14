package com.ledgerflow.ledger;

import com.ledgerflow.common.exception.DomainException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class MoneyUtils {

    public static final int INTERNAL_SCALE = 4;
    public static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_EVEN;

    private MoneyUtils() {
    }

    public static BigDecimal normalizePositiveAmount(BigDecimal amount) {
        if (amount == null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "invalid_amount", "Amount is required.");
        }
        BigDecimal normalized = amount.setScale(INTERNAL_SCALE, ROUNDING_MODE);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "invalid_amount", "Amount must be greater than zero.");
        }
        return normalized;
    }

    public static BigDecimal scale(BigDecimal amount) {
        if (amount == null) {
            return BigDecimal.ZERO.setScale(INTERNAL_SCALE, ROUNDING_MODE);
        }
        return amount.setScale(INTERNAL_SCALE, ROUNDING_MODE);
    }

    public static String normalizeCurrency(String currency) {
        if (currency == null || currency.isBlank() || currency.trim().length() != 3) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "invalid_currency", "Currency must be a 3-letter ISO code.");
        }
        return currency.trim().toUpperCase(Locale.ROOT);
    }
}
