package com.checkout.payment.gateway.controller;

import static com.checkout.payment.gateway.PaymentFixtures.CARD_NUMBER;
import static com.checkout.payment.gateway.PaymentFixtures.FUTURE_YEAR;
import static com.checkout.payment.gateway.PaymentFixtures.validJson;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.client.BankPaymentResponse;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * API contract of {@code GET /payments/{id}}. Payments are created through the real
 * {@code POST /payments} flow with only the bank client mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class GetPaymentControllerTest {

  @Autowired
  private MockMvc mvc;

  @MockBean
  private AcquiringBankClient bank;

  /** Processes a payment through the API and returns the id the gateway gave it. */
  private String createPayment(boolean authorizedByBank) throws Exception {
    given(bank.authorize(any())).willReturn(new BankPaymentResponse(authorizedByBank, ""));
    String body = mvc.perform(
            post("/payments").contentType(MediaType.APPLICATION_JSON).content(validJson()))
        .andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString();
    return JsonPath.read(body, "$.id");
  }

  @Test
  void existingPaymentIsReturnedWithAllFields() throws Exception {
    String id = createPayment(true);

    mvc.perform(get("/payments/" + id))
        .andExpect(status().isOk())
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(jsonPath("$.id").value(id))
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.card_number_last_four").value("8877"))
        .andExpect(jsonPath("$.expiry_month").value(12))
        .andExpect(jsonPath("$.expiry_year").value(FUTURE_YEAR))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(100));
  }

  @Test
  void declinedPaymentCanBeRetrieved() throws Exception {
    String id = createPayment(false);

    mvc.perform(get("/payments/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("Declined"));
  }

  @Test
  void retrievedPaymentNeverExposesFullCardNumberOrCvv() throws Exception {
    String id = createPayment(true);

    mvc.perform(get("/payments/" + id))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.cvv").doesNotExist())
        .andExpect(jsonPath("$.card_number").doesNotExist())
        .andExpect(content().string(not(containsString(CARD_NUMBER))));
  }

  @Test
  void unknownIdReturnsNotFound() throws Exception {
    mvc.perform(get("/payments/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Payment not found"));
  }

  @Test
  void invalidIdFormatReturnsBadRequest() throws Exception {
    mvc.perform(get("/payments/not-a-uuid"))
        .andExpect(status().isBadRequest());
  }
}
