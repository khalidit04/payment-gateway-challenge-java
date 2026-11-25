package com.checkout.payment.gateway.controller;

import static com.checkout.payment.gateway.PaymentFixtures.CARD_NUMBER;
import static com.checkout.payment.gateway.PaymentFixtures.FUTURE_YEAR;
import static com.checkout.payment.gateway.PaymentFixtures.validJson;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.client.BankPaymentResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * API contract of {@code POST /payments}. Controller, validation, service and error handling run
 * for real; only the bank client is mocked.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PostPaymentControllerTest {

  @Autowired
  private MockMvc mvc;

  @MockBean
  private AcquiringBankClient bank;

  private ResultActions postPayment(String json) throws Exception {
    return mvc.perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  @Test
  void authorizedPaymentReturnsCreatedWithMaskedCard() throws Exception {
    given(bank.authorize(any())).willReturn(new BankPaymentResponse(true, "code"));

    postPayment(validJson())
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/payments/")))
        .andExpect(header().string("Cache-Control", "no-store"))
        .andExpect(jsonPath("$.id").exists())
        .andExpect(jsonPath("$.status").value("Authorized"))
        .andExpect(jsonPath("$.card_number_last_four").value("8877"))
        .andExpect(jsonPath("$.expiry_month").value(12))
        .andExpect(jsonPath("$.expiry_year").value(FUTURE_YEAR))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(100))
        .andExpect(jsonPath("$.cvv").doesNotExist())
        .andExpect(jsonPath("$.card_number").doesNotExist())
        .andExpect(content().string(not(containsString(CARD_NUMBER))));

    verify(bank).authorize(any());
  }

  @Test
  void declinedPaymentReturnsCreatedWithDeclinedStatus() throws Exception {
    given(bank.authorize(any())).willReturn(new BankPaymentResponse(false, ""));

    postPayment(validJson())
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("Declined"))
        .andExpect(jsonPath("$.card_number_last_four").value("8877"));
  }

  @Test
  void invalidRequestIsRejectedAndBankIsNotCalled() throws Exception {
    String json = validJson().replace(CARD_NUMBER, "123");

    postPayment(json)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors.length()").value(1))
        .andExpect(jsonPath("$.errors[0]").value("card_number must be 14-19 digits"));

    verifyNoInteractions(bank);
  }

  @Test
  void missingFieldsAreAllReportedAsRejected() throws Exception {
    postPayment("{}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors.length()").value(6));

    verifyNoInteractions(bank);
  }

  @Test
  void expiredCardIsRejected() throws Exception {
    String json = validJson().replace("\"expiry_year\":" + FUTURE_YEAR, "\"expiry_year\":2000");

    postPayment(json)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));

    verifyNoInteractions(bank);
  }

  @Test
  void extremeExpiryYearIsRejectedNotServerError() throws Exception {
    String json = validJson().replace("\"expiry_year\":" + FUTURE_YEAR,
        "\"expiry_year\":2147483647");

    postPayment(json)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(jsonPath("$.errors[0]").value("expiry_year must be a four-digit year"));

    verifyNoInteractions(bank);
  }

  @Test
  void nonIntegerAmountIsRejected() throws Exception {
    String json = validJson().replace("\"amount\":100", "\"amount\":10.5");

    postPayment(json)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));

    verifyNoInteractions(bank);
  }

  @Test
  void malformedJsonIsRejected() throws Exception {
    postPayment("{not json")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));

    verifyNoInteractions(bank);
  }

  @Test
  void unexpectedErrorReturnsGenericInternalServerError() throws Exception {
    given(bank.authorize(any())).willThrow(new IllegalStateException("boom"));

    postPayment(validJson())
        .andExpect(status().isInternalServerError())
        .andExpect(jsonPath("$.message").value("Internal server error"))
        .andExpect(content().string(not(containsString("boom"))));
  }

  @Test
  void unsupportedContentTypeReturns415() throws Exception {
    mvc.perform(post("/payments").contentType(MediaType.TEXT_PLAIN).content(validJson()))
        .andExpect(status().isUnsupportedMediaType());

    verifyNoInteractions(bank);
  }
}
