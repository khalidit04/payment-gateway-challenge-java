package com.checkout.payment.gateway.exception;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.RejectedPaymentResponse;
import com.checkout.payment.gateway.observability.PaymentMetrics;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Extends {@link ResponseEntityExceptionHandler} so standard Spring MVC errors (405, 415, bad
 * path variable types, ...) keep their correct status codes. Only the two request-parsing cases
 * below are customised, because the assessment defines a "Rejected" outcome for them.
 */
@ControllerAdvice
public class CommonExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(CommonExceptionHandler.class);

  private final PaymentMetrics metrics;

  public CommonExceptionHandler(PaymentMetrics metrics) {
    this.metrics = metrics;
  }

  /** Validation failed: payment is Rejected and the bank is never called. */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status,
      WebRequest request) {
    List<String> errors = ex.getBindingResult().getAllErrors().stream()
        .map(DefaultMessageSourceResolvable::getDefaultMessage)
        .sorted()
        .toList();
    metrics.recordOutcome(PaymentStatus.REJECTED);
    LOG.warn("Payment rejected: {} validation error(s)", errors.size());
    return new ResponseEntity<>(new RejectedPaymentResponse(errors), HttpStatus.BAD_REQUEST);
  }

  /** Body missing, not JSON, or a field of the wrong type (e.g. amount 10.5): also Rejected. */
  @Override
  protected ResponseEntity<Object> handleHttpMessageNotReadable(
      HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status,
      WebRequest request) {
    metrics.recordOutcome(PaymentStatus.REJECTED);
    // The exception message can echo the offending value, so it is deliberately not logged.
    LOG.warn("Payment rejected: request body missing or malformed");
    return new ResponseEntity<>(
        new RejectedPaymentResponse(List.of("request body is missing or malformed")),
        HttpStatus.BAD_REQUEST);
  }

  @ExceptionHandler(PaymentNotFoundException.class)
  public ResponseEntity<ErrorResponse> handlePaymentNotFound(PaymentNotFoundException ex) {
    LOG.warn(ex.getMessage());
    return new ResponseEntity<>(new ErrorResponse("Payment not found"), HttpStatus.NOT_FOUND);
  }

  /** The bank gave no usable answer, so the payment outcome is unknown. Nothing is stored. */
  @ExceptionHandler(BankUnavailableException.class)
  public ResponseEntity<ErrorResponse> handleBankUnavailable(BankUnavailableException ex) {
    metrics.recordBankUnavailable();
    LOG.error("Acquiring bank unavailable", ex);
    return new ResponseEntity<>(new ErrorResponse("Acquiring bank unavailable"),
        HttpStatus.BAD_GATEWAY);
  }

  /** Safety net: never leak internals to the caller. */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
    LOG.error("Unexpected error", ex);
    return new ResponseEntity<>(new ErrorResponse("Internal server error"),
        HttpStatus.INTERNAL_SERVER_ERROR);
  }
}
