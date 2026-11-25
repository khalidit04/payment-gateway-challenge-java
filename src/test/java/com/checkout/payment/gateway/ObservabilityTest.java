package com.checkout.payment.gateway;

import static com.checkout.payment.gateway.PaymentFixtures.validJson;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.client.BankPaymentResponse;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Health, correlation ids and business metrics. */
@SpringBootTest
@AutoConfigureMockMvc
class ObservabilityTest {

  private static final String CORRELATION_HEADER = "X-Correlation-Id";

  @Autowired
  private MockMvc mvc;
  @Autowired
  private MeterRegistry registry;

  @MockBean
  private AcquiringBankClient bank;

  private double processed(String status) {
    return registry.counter("payments.processed", "status", status).count();
  }

  private void postPayment(String json) throws Exception {
    mvc.perform(post("/payments").contentType(MediaType.APPLICATION_JSON).content(json));
  }

  @Test
  void healthEndpointReportsUp() throws Exception {
    mvc.perform(get("/actuator/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"));
  }

  @Test
  void suppliedCorrelationIdIsEchoedInTheResponse() throws Exception {
    mvc.perform(get("/payments/" + UUID.randomUUID()).header(CORRELATION_HEADER, "abc-123"))
        .andExpect(header().string(CORRELATION_HEADER, "abc-123"));
  }

  @Test
  void correlationIdIsGeneratedWhenMissing() throws Exception {
    mvc.perform(get("/payments/" + UUID.randomUUID()))
        .andExpect(header().exists(CORRELATION_HEADER));
  }

  @Test
  void unsafeCorrelationIdIsReplaced() throws Exception {
    mvc.perform(get("/payments/" + UUID.randomUUID()).header(CORRELATION_HEADER, "bad id!"))
        .andExpect(header().string(CORRELATION_HEADER, not("bad id!")));
  }

  @Test
  void outcomesAreCountedByStatus() throws Exception {
    double authorized = processed("Authorized");
    double declined = processed("Declined");
    double rejected = processed("Rejected");

    given(bank.authorize(any())).willReturn(new BankPaymentResponse(true, "code"));
    postPayment(validJson());
    given(bank.authorize(any())).willReturn(new BankPaymentResponse(false, ""));
    postPayment(validJson());
    postPayment("{not json");

    assertThat(processed("Authorized")).isEqualTo(authorized + 1);
    assertThat(processed("Declined")).isEqualTo(declined + 1);
    assertThat(processed("Rejected")).isEqualTo(rejected + 1);
  }

  @Test
  void bankUnavailableIsCounted() throws Exception {
    double before = registry.counter("payments.bank.unavailable").count();
    given(bank.authorize(any())).willThrow(new BankUnavailableException("down"));

    postPayment(validJson());

    assertThat(registry.counter("payments.bank.unavailable").count()).isEqualTo(before + 1);
  }
}
