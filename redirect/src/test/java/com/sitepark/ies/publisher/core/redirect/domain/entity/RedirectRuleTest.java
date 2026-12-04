package com.sitepark.ies.publisher.core.redirect.domain.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RedirectRuleTest {

  private static final Instant T1 = Instant.parse("2026-01-01T00:00:00Z");
  private static final Instant T2 = Instant.parse("2026-02-01T00:00:00Z");
  private static final Instant T3 = Instant.parse("2026-03-01T00:00:00Z");

  private static RedirectRule.Builder rule() {
    return RedirectRule.builder()
        .siteId("1")
        .source("/Old")
        .target(RedirectTarget.article("42"))
        .status(RedirectStatus.FOUND);
  }

  @Test
  void testNormalizeSourceLikeTheDelivery() {
    String[][] cases = {
      {"/Old/", "/old"},
      {"old", "/old"},
      {"//Old//", "/old"},
      {" /A/B/ ", "/a/b"},
      {"/", "/"},
      {"", "/"},
      {"/ÄÖÜ", "/äöü"}
    };
    for (String[] c : cases) {
      assertThat(RedirectRule.normalizeSource(c[0]))
          .as("normalized source of '%s'", c[0])
          .isEqualTo(c[1]);
    }
  }

  @Test
  void testNormalizedSourceIsDerivedFromSource() {
    assertThat(rule().build().normalizedSource()).as("normalized source").isEqualTo("/old");
  }

  @Test
  void testBlankSourceIsRejected() {
    assertThatThrownBy(() -> rule().source(" ").build())
        .as("blank source")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testInvertedValidityIsRejected() {
    assertThatThrownBy(() -> rule().validFrom(T2).validUntil(T1).build())
        .as("validity ends before it starts")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testTimeLimitOnPermanentRedirectIsRejected() {
    assertThatThrownBy(() -> rule().status(RedirectStatus.MOVED_PERMANENTLY).validUntil(T1).build())
        .as("time limit on 301")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testTimeLimitOnTemporaryRedirectIsAccepted() {
    RedirectRule r = rule().status(RedirectStatus.TEMPORARY_REDIRECT).validUntil(T1).build();
    assertThat(r.validUntil()).as("valid until").isEqualTo(T1);
  }

  @Test
  void testAliasToUrlIsRejected() {
    assertThatThrownBy(
            () -> rule().status(RedirectStatus.ALIAS).target(RedirectTarget.url("/new")).build())
        .as("alias to a URL")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testAliasToArticleIsAccepted() {
    RedirectRule r = rule().status(RedirectStatus.ALIAS).build();
    assertThat(r.target()).as("target").isEqualTo(RedirectTarget.article("42"));
  }

  @Test
  void testUnlimitedRulesOverlap() {
    assertThat(rule().build().overlaps(rule().build())).as("overlap").isTrue();
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testSequentialValiditiesDoNotOverlap() {
    RedirectRule first = rule().validUntil(T2).build();
    RedirectRule second = rule().validFrom(T2).validUntil(T3).build();
    assertThat(first.overlaps(second)).as("end is exclusive").isFalse();
    assertThat(second.overlaps(first)).as("symmetric").isFalse();
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testIntersectingValiditiesOverlap() {
    RedirectRule first = rule().validFrom(T1).validUntil(T3).build();
    RedirectRule second = rule().validFrom(T2).build();
    assertThat(first.overlaps(second)).as("intersecting").isTrue();
    assertThat(second.overlaps(first)).as("symmetric").isTrue();
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeactivate() {
    RedirectRule r = rule().build().deactivate(T1);
    assertThat(r.active()).as("active").isFalse();
    assertThat(r.deactivatedSince()).as("deactivated since").isEqualTo(T1);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testIsValidAt() {
    RedirectRule r = rule().validFrom(T1).validUntil(T2).build();
    assertThat(r.isValidAt(T1.minusSeconds(1))).as("before").isFalse();
    assertThat(r.isValidAt(T1)).as("start is inclusive").isTrue();
    assertThat(r.isValidAt(T2)).as("end is exclusive").isFalse();
    assertThat(r.deactivate(T1).isValidAt(T1)).as("inactive").isFalse();
  }
}
