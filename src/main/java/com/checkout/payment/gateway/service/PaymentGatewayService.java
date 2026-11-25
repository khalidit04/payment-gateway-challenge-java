package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.client.AcquiringBankClient;
import com.checkout.payment.gateway.client.BankPaymentRequest;
import com.checkout.payment.gateway.client.BankPaymentResponse;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.observability.PaymentMetrics;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final PaymentsRepository paymentsRepository;
  private final AcquiringBankClient acquiringBankClient;
  private final PaymentMetrics metrics;

  public PaymentGatewayService(PaymentsRepository paymentsRepository,
      AcquiringBankClient acquiringBankClient, PaymentMetrics metrics) {
    this.paymentsRepository = paymentsRepository;
    this.acquiringBankClient = acquiringBankClient;
    this.metrics = metrics;
  }

  public Payment getPaymentById(UUID id) {
    LOG.debug("Requesting access to payment with ID {}", id);
    return paymentsRepository.get(id).orElseThrow(() -> new PaymentNotFoundException(id));
  }

  /**
   * Sends an already-validated request to the bank and stores the outcome.
   * If the bank gives no usable answer, BankUnavailableException propagates and nothing is
   * stored.
   */
  public Payment processPayment(PostPaymentRequest paymentRequest) {
    BankPaymentResponse bankResponse =
        acquiringBankClient.authorize(BankPaymentRequest.from(paymentRequest));
    PaymentStatus status =
        bankResponse.authorized() ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;

    Payment payment = new Payment(
        UUID.randomUUID(),
        status,
        lastFour(paymentRequest.cardNumber()),
        paymentRequest.expiryMonth(),
        paymentRequest.expiryYear(),
        paymentRequest.currency(),
        paymentRequest.amount());

    paymentsRepository.add(payment);
    metrics.recordOutcome(status);
    // The bank's authorization code is a reference, not card data: logging it lets support
    // trace this payment with the bank. It is not part of the merchant-facing response.
    LOG.info("Payment {} processed with status {} (bank authorization code: {})",
        payment.id(), status.getName(), bankResponse.authorizationCode());
    return payment;
  }

  private static String lastFour(String cardNumber) {
    return cardNumber.substring(cardNumber.length() - 4);
  }
}
