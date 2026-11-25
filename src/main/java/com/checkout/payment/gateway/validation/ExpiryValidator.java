package com.checkout.payment.gateway.validation;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.YearMonth;
import java.time.ZoneOffset;

/**
 * Card is valid through the end of its expiry month, so the current month is accepted.
 * Missing or out-of-range values are reported by the field-level constraints instead.
 */
public class ExpiryValidator implements ConstraintValidator<ValidExpiry, PostPaymentRequest> {

  @Override
  public boolean isValid(PostPaymentRequest request, ConstraintValidatorContext context) {
    Integer month = request.expiryMonth();
    Integer year = request.expiryYear();
    // Out-of-range values are reported by the @Min/@Max field constraints. They must be skipped
    // here: class-level validation still runs, and YearMonth.of throws for extreme years.
    if (month == null || year == null || month < 1 || month > 12 || year < 1000 || year > 9999) {
      return true;
    }

    // Deliberately a class-level violation with no property node: Spring resolves property
    // nodes through JavaBean getters, which records do not have.
    return !YearMonth.of(year, month).isBefore(YearMonth.now(ZoneOffset.UTC));
  }
}
