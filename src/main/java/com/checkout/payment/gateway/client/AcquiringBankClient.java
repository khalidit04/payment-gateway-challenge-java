package com.checkout.payment.gateway.client;

import com.checkout.payment.gateway.configuration.AcquiringBankProperties;
import com.checkout.payment.gateway.exception.BankUnavailableException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * Talks to the acquiring bank in the bank's own terms: it only knows {@link BankPaymentRequest}
 * and {@link BankPaymentResponse}. Translating from the merchant's request is the caller's job.
 */
@Component
public class AcquiringBankClient {

  private final RestTemplate restTemplate;
  private final String bankUrl;

  public AcquiringBankClient(RestTemplate restTemplate, AcquiringBankProperties properties) {
    this.restTemplate = restTemplate;
    this.bankUrl = properties.url();
  }

  /**
   * Asks the bank to authorize the payment.
   *
   * @return the bank's decision (authorized or not)
   * @throws BankUnavailableException if no usable answer could be obtained. Logging is left to
   *     the exception handler so each failure is logged once.
   */
  public BankPaymentResponse authorize(BankPaymentRequest request) {
    try {
      BankPaymentResponse response =
          restTemplate.postForObject(bankUrl, request, BankPaymentResponse.class);
      if (response == null || response.authorized() == null) {
        throw new BankUnavailableException("Acquiring bank returned an empty or incomplete reply");
      }
      return response;
    } catch (RestClientException ex) {
      // Covers 4xx/5xx from the bank (e.g. 503) as well as connection and read timeouts.
      throw new BankUnavailableException("Acquiring bank call failed", ex);
    }
  }
}
