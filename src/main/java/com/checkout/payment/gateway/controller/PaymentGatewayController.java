package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.model.GetPaymentResponse;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.PostPaymentResponse;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Tag(name = "Payments")
@RestController
@RequestMapping("/payments")
public class PaymentGatewayController {

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  @Operation(summary = "Retrieve a previously processed payment")
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Payment found"),
      @ApiResponse(responseCode = "400", description = "The id is not a valid UUID"),
      @ApiResponse(responseCode = "404", description = "No payment with this id")})
  @GetMapping("/{id}")
  public ResponseEntity<GetPaymentResponse> getPayment(@PathVariable UUID id) {
    Payment payment = paymentGatewayService.getPaymentById(id);
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .body(GetPaymentResponse.from(payment));
  }

  @Operation(summary = "Process a card payment through the acquiring bank")
  @ApiResponses({
      @ApiResponse(responseCode = "201",
          description = "Payment processed; status is Authorized or Declined"),
      @ApiResponse(responseCode = "400",
          description = "Rejected: invalid request, the bank was not called"),
      @ApiResponse(responseCode = "502",
          description = "Acquiring bank unavailable; outcome unknown, nothing stored")})
  @PostMapping
  public ResponseEntity<PostPaymentResponse> postPayment(
      @Valid @RequestBody PostPaymentRequest paymentRequest) {
    Payment payment = paymentGatewayService.processPayment(paymentRequest);
    URI location = ServletUriComponentsBuilder.fromCurrentRequest()
        .path("/{id}")
        .buildAndExpand(payment.id())
        .toUri();
    return ResponseEntity.created(location)
        .cacheControl(CacheControl.noStore())
        .body(PostPaymentResponse.from(payment));
  }
}
