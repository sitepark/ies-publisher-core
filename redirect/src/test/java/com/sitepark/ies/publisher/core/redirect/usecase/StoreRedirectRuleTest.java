package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleCollisionException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleConflictException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class StoreRedirectRuleTest {

  private AccessControl accessControl;
  private SiteRepository siteRepository;
  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;
  private RedirectPublisher publisher;
  private StoreRedirectRule useCase;

  @BeforeEach
  void setUp() {
    this.accessControl = mock();
    this.siteRepository = mock();
    this.ruleRepository = mock();
    this.groupRepository = mock();
    this.publisher = mock();
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(true);
    when(this.siteRepository.exists("1")).thenReturn(true);
    this.useCase =
        new StoreRedirectRule(
            this.accessControl,
            this.siteRepository,
            this.ruleRepository,
            this.groupRepository,
            this.publisher);
  }

  private static RedirectRule.Builder rule() {
    return RedirectRule.builder()
        .siteId("1")
        .source("/old")
        .target(RedirectTarget.article("42"))
        .status(RedirectStatus.MOVED_PERMANENTLY);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreate() {
    RedirectRule rule = rule().build();
    when(this.ruleRepository.create(rule)).thenReturn("7");

    assertThat(this.useCase.store(rule, false)).as("identifier").isEqualTo("7");
    verify(this.publisher).republish("1");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testAccessDenied() {
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(false);

    assertThatThrownBy(() -> this.useCase.store(rule().build(), false))
        .as("not allowed")
        .isInstanceOf(AccessDeniedException.class);
    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testPrefixRuleNeedsTheRight() {
    RedirectRule prefix = rule().matchType(RedirectMatchType.PREFIX).build();

    assertThatThrownBy(() -> this.useCase.store(prefix, false))
        .as("editors may not create prefix rules")
        .isInstanceOf(AccessDeniedException.class);

    when(this.accessControl.isAllowPrefixRules()).thenReturn(true);
    this.useCase.store(prefix, false);
    verify(this.ruleRepository).create(prefix);
  }

  @Test
  void testUnknownSite() {
    when(this.siteRepository.exists("1")).thenReturn(false);

    assertThatThrownBy(() -> this.useCase.store(rule().build(), false))
        .as("unknown site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testGroupOfAnotherSite() {
    RedirectGroup group = RedirectGroup.builder().id("g").siteId("2").name("g").build();
    when(this.groupRepository.get("g")).thenReturn(Optional.of(group));

    assertThatThrownBy(() -> this.useCase.store(rule().groupId("g").build(), false))
        .as("group of another site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testUnknownGroup() {
    when(this.groupRepository.get("g")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> this.useCase.store(rule().groupId("g").build(), false))
        .as("unknown group")
        .isInstanceOf(RedirectNotFoundException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCollisionIsRejected() {
    RedirectRule existing = rule().id("5").build();
    when(this.ruleRepository.findActiveBySource("1", "/old")).thenReturn(List.of(existing));

    assertThatThrownBy(() -> this.useCase.store(rule().source("/Old/").build(), false))
        .as("same normalized source")
        .isInstanceOfSatisfying(
            RedirectRuleCollisionException.class,
            e -> assertThat(e.getCollisions()).as("collisions").containsExactly(existing));
    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  void testNonOverlappingValidityDoesNotCollide() {
    Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
    Instant t2 = Instant.parse("2026-02-01T00:00:00Z");
    RedirectRule existing = rule().id("5").status(RedirectStatus.FOUND).validUntil(t1).build();
    when(this.ruleRepository.findActiveBySource("1", "/old")).thenReturn(List.of(existing));
    RedirectRule later = rule().status(RedirectStatus.FOUND).validFrom(t1).validUntil(t2).build();

    this.useCase.store(later, false);

    verify(this.ruleRepository).create(later);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testOverwriteDeactivatesCollidingRules() {
    RedirectRule existing = rule().id("5").build();
    when(this.ruleRepository.findActiveBySource("1", "/old")).thenReturn(List.of(existing));
    when(this.accessControl.isAllowOverwriteRedirects()).thenReturn(true);

    this.useCase.store(rule().build(), true);

    verify(this.ruleRepository).deactivate(org.mockito.ArgumentMatchers.eq("5"), any());
    verify(this.ruleRepository).create(any());
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testOverwriteNeedsTheRight() {
    RedirectRule existing = rule().id("5").build();
    when(this.ruleRepository.findActiveBySource("1", "/old")).thenReturn(List.of(existing));

    assertThatThrownBy(() -> this.useCase.store(rule().build(), true))
        .as("editors may not overwrite")
        .isInstanceOf(AccessDeniedException.class);
    verify(this.ruleRepository, never()).deactivate(any(), any());
  }

  @Test
  void testRuleDoesNotCollideWithItself() {
    RedirectRule stored = rule().id("5").version(3).build();
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(stored));
    when(this.ruleRepository.findActiveBySource("1", "/old")).thenReturn(List.of(stored));
    when(this.ruleRepository.update(stored)).thenReturn(true);

    assertThat(this.useCase.store(stored, false)).as("identifier").isEqualTo("5");
  }

  @Test
  void testInactiveRuleSkipsTheCollisionCheck() {
    this.useCase.store(rule().active(false).build(), false);

    verify(this.ruleRepository, never()).findActiveBySource(any(), any());
  }

  @Test
  void testUpdateOfUnknownRule() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> this.useCase.store(rule().id("5").build(), false))
        .as("unknown rule")
        .isInstanceOf(RedirectNotFoundException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testUpdateWithOutdatedVersion() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule().id("5").version(4).build()));

    assertThatThrownBy(() -> this.useCase.store(rule().id("5").version(3).build(), false))
        .as("outdated version")
        .isInstanceOf(RedirectRuleConflictException.class);
    verify(this.ruleRepository, never()).update(any());
  }

  @Test
  void testUpdateLostRaceAgainstAnotherWriter() {
    RedirectRule stored = rule().id("5").version(3).build();
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(stored));
    when(this.ruleRepository.update(stored)).thenReturn(false);

    assertThatThrownBy(() -> this.useCase.store(stored, false))
        .as("version changed between load and update")
        .isInstanceOf(RedirectRuleConflictException.class);
  }

  @Test
  void testSiteOfARuleCannotBeChanged() {
    when(this.accessControl.isAllowManageRedirects("2")).thenReturn(true);
    when(this.siteRepository.exists("2")).thenReturn(true);
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule().id("5").build()));

    assertThatThrownBy(() -> this.useCase.store(rule().id("5").siteId("2").build(), false))
        .as("site change")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }
}
