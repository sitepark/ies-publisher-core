package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GetPublishableRedirectRulesTest {

  private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
  private static final Instant T1 = Instant.parse("2026-02-01T00:00:00Z");
  private static final Instant T2 = Instant.parse("2026-03-01T00:00:00Z");
  private static final Instant NOW = Instant.parse("2026-01-15T00:00:00Z");

  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;
  private GetPublishableRedirectRules useCase;

  @BeforeEach
  void setUp() {
    this.ruleRepository = mock();
    this.groupRepository = mock();
    this.useCase = new GetPublishableRedirectRules(this.ruleRepository, this.groupRepository);
  }

  private static RedirectRule.Builder rule(String source) {
    return RedirectRule.builder()
        .id(source)
        .siteId("1")
        .source(source)
        .target(RedirectTarget.article("42"));
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testPermanentRuleIsPublishedWithoutNextChange() {
    when(this.ruleRepository.findActiveBySite("1")).thenReturn(List.of(rule("/Old/").build()));

    PublishableRedirectRules result = this.useCase.get("1", NOW);

    assertThat(result.redirects())
        .as("redirects")
        .extracting(PublishableRedirect::source)
        .containsExactly("/old");
    assertThat(result.nextChange()).as("next change").isNull();
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testRuleNotYetValidIsLeftOutAndAnnouncesItsStart() {
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(List.of(rule("/a").status(RedirectStatus.FOUND).validFrom(T1).build()));

    PublishableRedirectRules result = this.useCase.get("1", NOW);

    assertThat(result.redirects()).as("redirects").isEmpty();
    assertThat(result.nextChange()).as("next change").isEqualTo(T1);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testRuleExpiresAtItsEnd() {
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(
            List.of(
                rule("/a").status(RedirectStatus.FOUND).validUntil(T2).build(),
                rule("/b").status(RedirectStatus.FOUND).validUntil(T1).build(),
                rule("/c").status(RedirectStatus.FOUND).validUntil(T0).build()));

    PublishableRedirectRules result = this.useCase.get("1", NOW);

    assertThat(result.redirects()).as("expired rule left out").hasSize(2);
    assertThat(result.nextChange()).as("earliest future boundary").isEqualTo(T1);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testTemporaryRuleTakesTheLimitOfItsGroup() {
    RedirectGroup group =
        RedirectGroup.builder().id("g").siteId("1").name("Campaign").validUntil(T1).build();
    when(this.groupRepository.get("g")).thenReturn(Optional.of(group));
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(
            List.of(
                rule("/a").groupId("g").status(RedirectStatus.FOUND).build(),
                rule("/b").groupId("g").status(RedirectStatus.FOUND).validUntil(T2).build()));

    PublishableRedirectRules expiredGroup = this.useCase.get("1", T1);
    PublishableRedirectRules running = this.useCase.get("1", NOW);

    assertThat(running.redirects())
        .as("group name is published")
        .extracting(PublishableRedirect::groupName)
        .containsOnly("Campaign");
    assertThat(running.nextChange()).as("group limit").isEqualTo(T1);
    assertThat(expiredGroup.redirects())
        .as("only the rule with an own limit stays")
        .extracting(PublishableRedirect::source)
        .containsExactly("/b");
  }

  @Test
  void testPermanentRuleIgnoresTheLimitOfItsGroup() {
    RedirectGroup group =
        RedirectGroup.builder().id("g").siteId("1").name("Campaign").validUntil(T0).build();
    when(this.groupRepository.get("g")).thenReturn(Optional.of(group));
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(List.of(rule("/a").groupId("g").build()));

    assertThat(this.useCase.get("1", NOW).redirects())
        .as("permanent redirect survives its group")
        .hasSize(1);
  }
}
