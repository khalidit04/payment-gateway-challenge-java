package com.checkout.payment.gateway.controller;

import static com.checkout.payment.gateway.PaymentFixtures.CARD_NUMBER;
import static com.checkout.payment.gateway.PaymentFixtures.FUTURE_YEAR;
import static com.checkout.payment.gateway.PaymentFixtures.paymentJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestTemplate;

/**
 * Whole application with only the bank's HTTP endpoint stubbed. These few tests prove the layers
 * are wired together; the detailed behaviour is covered by the smaller tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class PaymentGatewayIntegrationTest {

  private static final String BANK_URL = "http://localhost:8080/payments";

  @Autowired
  private MockMvc mvc;
  @Autowired
  private RestTemplate restTemplate;

  private MockRestServiceServer bank;

  @BeforeEach
  void setUp() {
    bank = MockRestServiceServer.bindTo(restTemplate).build();
  }

  private static String validJson() {
    return paymentJson(4);
  }

  private ResultActions postPayment(String json) throws Exception {
    return mvc.perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  @Test
  void authorizedPaymentIsSentToTheBankInItsFormatAndReturnedAuthorized() throws Exception {
    bank.expect(requestTo(BANK_URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(MockRestRequestMatchers.jsonPath("$.card_number").value(CARD_NUMBER))
        .andExpect(MockRestRequestMatchers.jsonPath("$.expiry_date")
            .value("04/" + FUTURE_YEAR))
        .andExpect(MockRestRequestMatchers.jsonPath("$.currency").value("GBP"))
        .andExpect(MockRestRequestMatchers.jsonPath("$.amount").value(100))
        .andExpect(MockRestRequestMatchers.jsonPath("$.cvv").value("123"))
        .andRespond(withSuccess(
            "{\"authorized\":true,\"authorization_code\":\"abc\"}", MediaType.APPLICATION_JSON));

    postPayment(validJson())
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.card_number_last_four").value("8877"));

    bank.verify();
  }

  @Test
  void bankServiceUnavailableIsReturnedAsBadGateway() throws Exception {
    bank.expect(requestTo(BANK_URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

    postPayment(validJson())
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.message").value("Acquiring bank unavailable"));

    bank.verify();
  }

  @Test
  void cardNumberAndCvvAreNeverLogged(CapturedOutput output) throws Exception {
    bank.expect(requestTo(BANK_URL))
        .andRespond(withSuccess(
            "{\"authorized\":true,\"authorization_code\":\"abc\"}", MediaType.APPLICATION_JSON));
    postPayment(validJson()).andExpect(status().isCreated());

    bank.reset();
    bank.expect(requestTo(BANK_URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
    postPayment(validJson()).andExpect(status().isBadGateway());

    postPayment(validJson().replace("\"cvv\":\"123\"", "\"cvv\":\"1\""))
        .andExpect(status().isBadRequest());

    assertThat(output.getAll()).doesNotContain(CARD_NUMBER).doesNotContain("\"cvv\"");
  }
}
