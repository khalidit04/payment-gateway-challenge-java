package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.UUID;

/** Response of {@code GET /payments/{id}}. */
public record GetPaymentResponse(
    @JsonProperty("id") UUID id,
    @JsonProperty("status") PaymentStatus status,
    @JsonProperty("card_number_last_four") String cardNumberLastFour,
    @JsonProperty("expiry_month") int expiryMonth,
    @JsonProperty("expiry_year") int expiryYear,
    @JsonProperty("currency") String currency,
    @JsonProperty("amount") int amount) {

  public static GetPaymentResponse from(Payment payment) {
    return new GetPaymentResponse(
        payment.id(),
        payment.status(),
        payment.cardNumberLastFour(),
        payment.expiryMonth(),
        payment.expiryYear(),
        payment.currency(),
        payment.amount());
  }
}
