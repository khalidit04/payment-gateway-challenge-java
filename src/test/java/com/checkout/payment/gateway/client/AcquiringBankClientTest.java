package com.checkout.payment.gateway.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.checkout.payment.gateway.configuration.AcquiringBankProperties;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import java.io.IOException;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class AcquiringBankClientTest {

  private static final String BANK_URL = "http://localhost:8080/payments";
  private static final String CARD_NUMBER = "2222405343248877";
  private static final String AUTH_CODE = "0bb07405-6d44-4b50-a14f-7ae0beff13ad";

  private MockRestServiceServer bank;
  private AcquiringBankClient client;

  @BeforeEach
  void setUp() {
    RestTemplate restTemplate = new RestTemplate();
    bank = MockRestServiceServer.createServer(restTemplate);
    client = new AcquiringBankClient(restTemplate,
        new AcquiringBankProperties(BANK_URL, Duration.ofSeconds(1), Duration.ofSeconds(1)));
  }

  private static BankPaymentRequest request() {
    return new BankPaymentRequest(CARD_NUMBER, "04/2030", "GBP", 100, "123");
  }

  @Test
  void authorizedResponseIsMapped() {
    bank.expect(requestTo(BANK_URL))
        .andExpect(method(HttpMethod.POST))
        .andRespond(withSuccess(
            "{\"authorized\":true,\"authorization_code\":\"" + AUTH_CODE + "\"}",
            MediaType.APPLICATION_JSON));

    BankPaymentResponse response = client.authorize(request());

    assertThat(response.authorized()).isTrue();
    assertThat(response.authorizationCode()).isEqualTo(AUTH_CODE);
    bank.verify();
  }

  @Test
  void unauthorizedResponseIsMapped() {
    bank.expect(requestTo(BANK_URL))
        .andRespond(withSuccess(
            "{\"authorized\":false,\"authorization_code\":\"\"}", MediaType.APPLICATION_JSON));

    BankPaymentResponse response = client.authorize(request());

    assertThat(response.authorized()).isFalse();
    bank.verify();
  }

  @Test
  void requestIsSentInTheFormatTheBankExpects() {
    bank.expect(requestTo(BANK_URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.card_number").value(CARD_NUMBER))
        .andExpect(jsonPath("$.expiry_date").value("04/2030"))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(100))
        .andExpect(jsonPath("$.cvv").value("123"))
        .andRespond(withSuccess(
            "{\"authorized\":true,\"authorization_code\":\"" + AUTH_CODE + "\"}",
            MediaType.APPLICATION_JSON));

    client.authorize(request());

    bank.verify();
  }

  @Test
  void bankServiceUnavailableThrowsBankUnavailable() {
    bank.expect(requestTo(BANK_URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

    assertThatThrownBy(() -> client.authorize(request()))
        .isInstanceOf(BankUnavailableException.class)
        .message().doesNotContain(CARD_NUMBER);
  }

  @Test
  void bankBadRequestThrowsBankUnavailable() {
    bank.expect(requestTo(BANK_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

    assertThatThrownBy(() -> client.authorize(request()))
        .isInstanceOf(BankUnavailableException.class);
  }

  @Test
  void connectionFailureThrowsBankUnavailable() {
    bank.expect(requestTo(BANK_URL)).andRespond(withException(new IOException("timed out")));

    assertThatThrownBy(() -> client.authorize(request()))
        .isInstanceOf(BankUnavailableException.class);
  }

  @Test
  void emptyBankResponseThrowsBankUnavailable() {
    bank.expect(requestTo(BANK_URL)).andRespond(withStatus(HttpStatus.OK));

    assertThatThrownBy(() -> client.authorize(request()))
        .isInstanceOf(BankUnavailableException.class);
  }

  @Test
  void bankResponseMissingAuthorizedFlagThrowsBankUnavailable() {
    bank.expect(requestTo(BANK_URL))
        .andRespond(withSuccess("{\"authorization_code\":\"x\"}", MediaType.APPLICATION_JSON));

    assertThatThrownBy(() -> client.authorize(request()))
        .isInstanceOf(BankUnavailableException.class);
  }
}
