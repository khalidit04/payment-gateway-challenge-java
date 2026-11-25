package com.checkout.payment.gateway.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class AcquiringBankPropertiesTest {

  @Configuration
  @EnableConfigurationProperties(AcquiringBankProperties.class)
  static class TestConfig {

  }

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner().withUserConfiguration(TestConfig.class);

  @Test
  void validPropertiesAreBound() {
    runner.withPropertyValues(
            "acquiring-bank.url=http://localhost:8080/payments",
            "acquiring-bank.connect-timeout=2s",
            "acquiring-bank.read-timeout=5s")
        .run(context -> {
          assertThat(context).hasNotFailed();
          AcquiringBankProperties properties = context.getBean(AcquiringBankProperties.class);
          assertThat(properties.url()).isEqualTo("http://localhost:8080/payments");
          assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
          assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(5));
        });
  }

  @Test
  void blankUrlFailsStartup() {
    runner.withPropertyValues(
            "acquiring-bank.url=",
            "acquiring-bank.connect-timeout=2s",
            "acquiring-bank.read-timeout=5s")
        .run(context -> assertThat(context).hasFailed());
  }

  @Test
  void missingTimeoutFailsStartup() {
    runner.withPropertyValues(
            "acquiring-bank.url=http://localhost:8080/payments",
            "acquiring-bank.connect-timeout=2s")
        .run(context -> assertThat(context).hasFailed());
  }
}
