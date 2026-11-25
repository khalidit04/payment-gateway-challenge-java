package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import java.util.List;

/**
 * Returned when a payment request fails validation. The bank is never called for these.
 */
public record RejectedPaymentResponse(PaymentStatus status, List<String> errors) {

  public RejectedPaymentResponse(List<String> errors) {
    this(PaymentStatus.REJECTED, errors);
  }
}
