package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import java.util.UUID;

/**
 * A processed payment as the gateway stores it. Holds only the last four card digits, so it is
 * safe to log. API response classes are built from this; it is not itself an API contract.
 */
public record Payment(
    UUID id,
    PaymentStatus status,
    String cardNumberLastFour,
    int expiryMonth,
    int expiryYear,
    String currency,
    int amount) {

}
