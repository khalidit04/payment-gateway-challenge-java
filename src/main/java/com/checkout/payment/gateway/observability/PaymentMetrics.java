package com.checkout.payment.gateway.observability;

import com.checkout.payment.gateway.enums.PaymentStatus;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

/**
 * Business metrics for the gateway, exposed at {@code /actuator/metrics}.
 *
 * <ul>
 *   <li>{@code payments.processed} tagged by {@code status} (Authorized, Declined, Rejected):
 *       the approval and rejection rates.</li>
 *   <li>{@code payments.bank.unavailable}: how often the bank gave no usable answer.</li>
 * </ul>
 *
 * Tags only ever hold the status, never card data.
 */
@Component
public class PaymentMetrics {

  private final MeterRegistry registry;

  public PaymentMetrics(MeterRegistry registry) {
    this.registry = registry;
  }

  public void recordOutcome(PaymentStatus status) {
    registry.counter("payments.processed", "status", status.getName()).increment();
  }

  public void recordBankUnavailable() {
    registry.counter("payments.bank.unavailable").increment();
  }
}
