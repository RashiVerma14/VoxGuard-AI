package com.voxguard.common;

import java.util.regex.Pattern;

/**
 * Deterministic PII & credential redaction utility for logs, restricted transcripts, and audit trails.
 */
public final class PiiMasker {

    private static final Pattern SSN_PATTERN = Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern CARD_PATTERN = Pattern.compile("\\b(?:\\d[ -]*?){13,19}\\b");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");
    private static final Pattern PHONE_PATTERN = Pattern.compile("\\b(?:\\+?1[-.\\s]?)?\\(?\\d{3}\\)?[-.\\s]\\d{3}[-.\\s]\\d{4}\\b");
    private static final Pattern API_KEY_PATTERN = Pattern.compile("\\b(?:sk-|gsk_|Bearer\\s+)[A-Za-z0-9_\\-]{12,}\\b");
    private static final Pattern CVV_PIN_PATTERN = Pattern.compile("(?i)\\b(cvv|cvc|pin|otp|passcode)\\s*(?:is|:|=)?\\s*\\d{3,6}\\b");

    private PiiMasker() {
    }

    public static String maskSensitiveData(String input) {
        if (input == null || input.isBlank()) {
            return input;
        }
        String masked = API_KEY_PATTERN.matcher(input).replaceAll("[REDACTED_KEY]");
        masked = SSN_PATTERN.matcher(masked).replaceAll("***-**-****");
        masked = CARD_PATTERN.matcher(masked).replaceAll("[REDACTED_CARD]");
        masked = CVV_PIN_PATTERN.matcher(masked).replaceAll("$1 [REDACTED]");
        masked = EMAIL_PATTERN.matcher(masked).replaceAll("[REDACTED_EMAIL]");
        masked = PHONE_PATTERN.matcher(masked).replaceAll("[REDACTED_PHONE]");
        return masked;
    }

    public static String maskCustomerReference(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            return "anon-unknown";
        }
        if (customerId.length() <= 4) {
            return "****";
        }
        return "cust-***" + customerId.substring(customerId.length() - 4);
    }
}
