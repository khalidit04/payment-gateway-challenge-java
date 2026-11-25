package com.checkout.payment.gateway.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * {@code authorized} is a {@code Boolean}, not a {@code boolean}: a reply that omits it must be
 * detectable as incomplete rather than silently read as "not authorized".
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record BankPaymentResponse(
    @JsonProperty("authorized") Boolean authorized,
    @JsonProperty("authorization_code") String authorizationCode) {

}
