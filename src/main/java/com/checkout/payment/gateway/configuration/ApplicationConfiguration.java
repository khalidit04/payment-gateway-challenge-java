package com.checkout.payment.gateway.configuration;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
@EnableConfigurationProperties(AcquiringBankProperties.class)
public class ApplicationConfiguration {

  /** RestTemplate used for the acquiring bank; timeouts come from {@code acquiring-bank.*}. */
  @Bean
  public RestTemplate bankRestTemplate(RestTemplateBuilder builder,
      AcquiringBankProperties properties) {
    return builder
        .setConnectTimeout(properties.connectTimeout())
        .setReadTimeout(properties.readTimeout())
        .build();
  }
}
