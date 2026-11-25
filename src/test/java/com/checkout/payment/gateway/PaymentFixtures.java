package com.checkout.payment.gateway;

import java.time.Year;
import java.time.ZoneOffset;

/** Shared request data for the API-level tests. */
public final class PaymentFixtures {

  public static final String CARD_NUMBER = "2222405343248877";
  public static final int FUTURE_YEAR = Year.now(ZoneOffset.UTC).getValue() + 1;

  private PaymentFixtures() {
  }

  /** A valid request body: GBP 1.00, card ending 7 (the simulator authorizes it). */
  public static String validJson() {
    return paymentJson(12);
  }

  public static String paymentJson(int expiryMonth) {
    return "{\"card_number\":\"" + CARD_NUMBER + "\",\"expiry_month\":" + expiryMonth
        + ",\"expiry_year\":" + FUTURE_YEAR
        + ",\"currency\":\"GBP\",\"amount\":100,\"cvv\":\"123\"}";
  }
}
