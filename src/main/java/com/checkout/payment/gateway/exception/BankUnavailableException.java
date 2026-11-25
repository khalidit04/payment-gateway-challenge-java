package com.checkout.payment.gateway.exception;

/**
 * The acquiring bank could not give us an answer (5xx, unexpected 4xx, timeout, empty body).
 * This is not a Declined payment: we simply do not know the outcome.
 */
public class BankUnavailableException extends RuntimeException {

  public BankUnavailableException(String message) {
    super(message);
  }

  public BankUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
