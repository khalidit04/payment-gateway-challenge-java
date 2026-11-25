package com.checkout.payment.gateway.client;

import static org.assertj.core.api.Assertions.assertThat;

import com.checkout.payment.gateway.model.PostPaymentRequest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BankPaymentRequestTest {

  @ParameterizedTest
  @CsvSource({"4, 04/2030", "12, 12/2030"})
  void expiryIsFormattedAsTwoDigitMonthAndFourDigitYear(int month, String expected) {
    PostPaymentRequest request =
        new PostPaymentRequest("2222405343248877", month, 2030, "GBP", 100, "123");

    assertThat(BankPaymentRequest.from(request).expiryDate()).isEqualTo(expected);
  }
}
