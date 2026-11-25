package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.validation.ValidExpiry;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

@ValidExpiry
public record PostPaymentRequest(
    @JsonProperty("card_number")
    @NotNull(message = "card_number is required")
    @Pattern(regexp = "\\d{14,19}", message = "card_number must be 14-19 digits")
    String cardNumber,

    @JsonProperty("expiry_month")
    @NotNull(message = "expiry_month is required")
    @Min(value = 1, message = "expiry_month must be between 1 and 12")
    @Max(value = 12, message = "expiry_month must be between 1 and 12")
    Integer expiryMonth,

    @JsonProperty("expiry_year")
    @NotNull(message = "expiry_year is required")
    @Min(value = 1000, message = "expiry_year must be a four-digit year")
    @Max(value = 9999, message = "expiry_year must be a four-digit year")
    Integer expiryYear,

    @JsonProperty("currency")
    @NotNull(message = "currency is required")
    @Pattern(regexp = "USD|GBP|EUR", message = "currency must be one of USD, GBP, EUR")
    String currency,

    @JsonProperty("amount")
    @NotNull(message = "amount is required")
    @Positive(message = "amount must be a positive integer (minor currency units)")
    Integer amount,

    @JsonProperty("cvv")
    @NotNull(message = "cvv is required")
    @Pattern(regexp = "\\d{3,4}", message = "cvv must be 3-4 digits")
    String cvv) {

  // Never print the card number or CVV.
  @Override
  public String toString() {
    return "PostPaymentRequest{" +
        "expiryMonth=" + expiryMonth +
        ", expiryYear=" + expiryYear +
        ", currency='" + currency + '\'' +
        ", amount=" + amount +
        '}';
  }
}
