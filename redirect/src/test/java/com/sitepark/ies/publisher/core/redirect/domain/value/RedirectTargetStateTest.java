package com.sitepark.ies.publisher.core.redirect.domain.value;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import nl.jqno.equalsverifier.EqualsVerifier;
import nl.jqno.equalsverifier.Warning;
import org.junit.jupiter.api.Test;

class RedirectTargetStateTest {

  @Test
  void testEquals() {
    EqualsVerifier.forClass(RedirectTargetState.class).suppress(Warning.NULL_FIELDS).verify();
  }

  @Test
  void testArticleIdRequired() {
    assertThatThrownBy(() -> new RedirectTargetState(null, RedirectTargetStatus.ONLINE))
        .as("state without article")
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void testStatusRequired() {
    assertThatThrownBy(() -> new RedirectTargetState("1", null))
        .as("state without status")
        .isInstanceOf(NullPointerException.class);
  }
}
