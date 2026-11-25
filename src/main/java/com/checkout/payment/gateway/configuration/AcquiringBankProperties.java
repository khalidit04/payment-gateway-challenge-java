package com.checkout.payment.gateway.configuration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Settings for the acquiring bank connection. Bound from {@code acquiring-bank.*} properties and
 * validated at startup, so a missing or blank value fails fast instead of at the first payment.
 */
@Validated
@ConfigurationProperties(prefix = "acquiring-bank")
public record AcquiringBankProperties(
    @NotBlank String url,
    @NotNull Duration connectTimeout,
    @NotNull Duration readTimeout) {

}
