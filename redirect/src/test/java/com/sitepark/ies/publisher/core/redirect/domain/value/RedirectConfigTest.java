package com.sitepark.ies.publisher.core.redirect.domain.value;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RedirectConfigTest {

  @Test
  void testDefaultRetentionIsNinetyDays() {
    assertThat(RedirectConfig.DEFAULT.retention()).as("retention").isEqualTo(Duration.ofDays(90));
  }

  @Test
  void testRetentionOfLessThanOneDayIsRejected() {
    assertThatThrownBy(() -> new RedirectConfig(0))
        .as("zero days")
        .isInstanceOf(IllegalArgumentException.class);
  }
}
