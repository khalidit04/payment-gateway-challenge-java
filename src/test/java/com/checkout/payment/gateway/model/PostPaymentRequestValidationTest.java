package com.checkout.payment.gateway.model;

import static jakarta.validation.Validation.buildDefaultValidatorFactory;
import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validator;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PostPaymentRequestValidationTest {

  private static final int FUTURE_YEAR = Year.now(ZoneOffset.UTC).getValue() + 1;
  /** Property path of a class-level violation (the expiry rule spans month and year). */
  private static final String CLASS_LEVEL = "";
  private static Validator validator;

  @BeforeAll
  static void setUp() {
    validator = buildDefaultValidatorFactory().getValidator();
  }

  private static PostPaymentRequest valid() {
    return new PostPaymentRequest("2222405343248877", 12, FUTURE_YEAR, "GBP", 100, "123");
  }

  private static PostPaymentRequest withCardNumber(String value) {
    return new PostPaymentRequest(value, 12, FUTURE_YEAR, "GBP", 100, "123");
  }

  private static PostPaymentRequest withExpiry(Integer month, Integer year) {
    return new PostPaymentRequest("2222405343248877", month, year, "GBP", 100, "123");
  }

  private static PostPaymentRequest withCurrency(String value) {
    return new PostPaymentRequest("2222405343248877", 12, FUTURE_YEAR, value, 100, "123");
  }

  private static PostPaymentRequest withAmount(Integer value) {
    return new PostPaymentRequest("2222405343248877", 12, FUTURE_YEAR, "GBP", value, "123");
  }

  private static PostPaymentRequest withCvv(String value) {
    return new PostPaymentRequest("2222405343248877", 12, FUTURE_YEAR, "GBP", 100, value);
  }

  private static Set<String> invalidFields(PostPaymentRequest request) {
    return validator.validate(request).stream()
        .map(violation -> violation.getPropertyPath().toString())
        .collect(Collectors.toSet());
  }

  @Test
  void validRequestHasNoViolations() {
    assertThat(invalidFields(valid())).isEmpty();
  }

  // card number

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "1234567890123", "12345678901234567890", "1234abcd5678efgh",
      "2222 4053 4324 8877", "-222240534324887"})
  void invalidCardNumberIsRejected(String cardNumber) {
    assertThat(invalidFields(withCardNumber(cardNumber))).containsExactly("cardNumber");
  }

  @ParameterizedTest
  @ValueSource(strings = {"12345678901234", "1234567890123456789"})
  void cardNumberBoundaryLengthsAreAccepted(String cardNumber) {
    assertThat(invalidFields(withCardNumber(cardNumber))).isEmpty();
  }

  // expiry

  @ParameterizedTest
  @NullSource
  @ValueSource(ints = {0, 13, -1})
  void invalidExpiryMonthIsRejected(Integer month) {
    assertThat(invalidFields(withExpiry(month, FUTURE_YEAR))).containsExactly("expiryMonth");
  }

  @Test
  void missingExpiryYearIsRejected() {
    assertThat(invalidFields(withExpiry(12, null))).containsExactly("expiryYear");
  }

  @Test
  void expiryInPastYearIsRejected() {
    assertThat(invalidFields(withExpiry(12, 2000))).containsExactly(CLASS_LEVEL);
  }

  @ParameterizedTest
  @ValueSource(ints = {0, 999, 10000, Integer.MAX_VALUE, Integer.MIN_VALUE})
  void expiryYearOutsideFourDigitsIsRejectedWithoutError(int year) {
    assertThat(invalidFields(withExpiry(12, year))).containsExactly("expiryYear");
  }

  @Test
  void expiryInPreviousMonthIsRejected() {
    YearMonth lastMonth = YearMonth.now(ZoneOffset.UTC).minusMonths(1);
    assertThat(invalidFields(withExpiry(lastMonth.getMonthValue(), lastMonth.getYear())))
        .containsExactly(CLASS_LEVEL);
  }

  @Test
  void expiryInCurrentMonthIsAccepted() {
    YearMonth now = YearMonth.now(ZoneOffset.UTC);
    assertThat(invalidFields(withExpiry(now.getMonthValue(), now.getYear()))).isEmpty();
  }

  // currency

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "US", "USDX", "JPY", "usd", "12A"})
  void invalidCurrencyIsRejected(String currency) {
    assertThat(invalidFields(withCurrency(currency))).containsExactly("currency");
  }

  @ParameterizedTest
  @ValueSource(strings = {"USD", "GBP", "EUR"})
  void supportedCurrenciesAreAccepted(String currency) {
    assertThat(invalidFields(withCurrency(currency))).isEmpty();
  }

  // amount

  @ParameterizedTest
  @NullSource
  @ValueSource(ints = {0, -1})
  void invalidAmountIsRejected(Integer amount) {
    assertThat(invalidFields(withAmount(amount))).containsExactly("amount");
  }

  @Test
  void minimumAmountIsAccepted() {
    assertThat(invalidFields(withAmount(1))).isEmpty();
  }

  // cvv

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "12", "12345", "12a", "1 2"})
  void invalidCvvIsRejected(String cvv) {
    assertThat(invalidFields(withCvv(cvv))).containsExactly("cvv");
  }

  @ParameterizedTest
  @ValueSource(strings = {"123", "1234", "012"})
  void validCvvIsAccepted(String cvv) {
    assertThat(invalidFields(withCvv(cvv))).isEmpty();
  }

  // logging safety

  @Test
  void toStringDoesNotLeakCardNumberOrCvv() {
    String text = valid().toString();
    assertThat(text).doesNotContain("2222405343248877");
    assertThat(text).doesNotContain("cvv").doesNotContain("cardNumber");
  }
}
