package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectGroupNotEmptyException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RedirectRuleLifecycleTest {

  private AccessControl accessControl;
  private SiteRepository siteRepository;
  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;
  private RedirectPublisher publisher;

  private static RedirectRule rule(boolean active) {
    return RedirectRule.builder()
        .id("5")
        .siteId("1")
        .source("/old")
        .target(RedirectTarget.article("42"))
        .active(active)
        .build();
  }

  private static RedirectGroup group() {
    return RedirectGroup.builder().id("g").siteId("1").name("Campaign").build();
  }

  @BeforeEach
  void setUp() {
    this.accessControl = mock();
    this.siteRepository = mock();
    this.ruleRepository = mock();
    this.groupRepository = mock();
    this.publisher = mock();
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(true);
    when(this.siteRepository.exists("1")).thenReturn(true);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeactivate() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule(true)));

    new DeactivateRedirectRule(this.accessControl, this.ruleRepository, this.publisher)
        .deactivate("5");

    verify(this.ruleRepository).deactivate(eq("5"), any());
    verify(this.publisher).republish("1");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeactivateKeepsAnInactiveRuleAsItIs() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule(false)));

    new DeactivateRedirectRule(this.accessControl, this.ruleRepository, this.publisher)
        .deactivate("5");

    verify(this.ruleRepository, never()).deactivate(any(), any());
    verify(this.publisher, never()).republish(any());
  }

  @Test
  void testDeactivateUnknownRule() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.empty());
    var useCase =
        new DeactivateRedirectRule(this.accessControl, this.ruleRepository, this.publisher);

    assertThatThrownBy(() -> useCase.deactivate("5"))
        .as("unknown rule")
        .isInstanceOf(RedirectNotFoundException.class);
  }

  @Test
  void testDeactivateAccessDenied() {
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(false);
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule(true)));
    var useCase =
        new DeactivateRedirectRule(this.accessControl, this.ruleRepository, this.publisher);

    assertThatThrownBy(() -> useCase.deactivate("5"))
        .as("not allowed")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDelete() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule(true)));

    new DeleteRedirectRule(this.accessControl, this.ruleRepository, this.publisher).delete("5");

    verify(this.ruleRepository).remove("5");
    verify(this.publisher).republish("1");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeleteAccessDenied() {
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(false);
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule(true)));
    var useCase = new DeleteRedirectRule(this.accessControl, this.ruleRepository, this.publisher);

    assertThatThrownBy(() -> useCase.delete("5"))
        .as("not allowed")
        .isInstanceOf(AccessDeniedException.class);
    verify(this.ruleRepository, never()).remove(any());
    verify(this.publisher, never()).republish(any());
  }

  @Test
  void testStoreGroupCreate() {
    RedirectGroup group = RedirectGroup.builder().siteId("1").name("Campaign").build();
    when(this.groupRepository.create(group)).thenReturn("g");

    String id =
        new StoreRedirectGroup(
                this.accessControl, this.siteRepository, this.groupRepository, this.publisher)
            .store(group);

    org.assertj.core.api.Assertions.assertThat(id).as("identifier").isEqualTo("g");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testStoreGroupUpdate() {
    when(this.groupRepository.get("g")).thenReturn(Optional.of(group()));

    new StoreRedirectGroup(
            this.accessControl, this.siteRepository, this.groupRepository, this.publisher)
        .store(group());

    verify(this.groupRepository).update(group());
    verify(this.publisher).republish("1");
  }

  @Test
  void testStoreGroupOfUnknownSite() {
    when(this.siteRepository.exists("1")).thenReturn(false);
    var useCase =
        new StoreRedirectGroup(
            this.accessControl, this.siteRepository, this.groupRepository, this.publisher);

    assertThatThrownBy(() -> useCase.store(group()))
        .as("unknown site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testDeleteGroup() {
    when(this.groupRepository.get("g")).thenReturn(Optional.of(group()));
    when(this.ruleRepository.countByGroup("g")).thenReturn(0);

    new DeleteRedirectGroup(this.accessControl, this.groupRepository, this.ruleRepository)
        .delete("g");

    verify(this.groupRepository).remove("g");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeleteGroupWithRules() {
    when(this.groupRepository.get("g")).thenReturn(Optional.of(group()));
    when(this.ruleRepository.countByGroup("g")).thenReturn(2);
    var useCase =
        new DeleteRedirectGroup(this.accessControl, this.groupRepository, this.ruleRepository);

    assertThatThrownBy(() -> useCase.delete("g"))
        .as("group with rules")
        .isInstanceOf(RedirectGroupNotEmptyException.class);
    verify(this.groupRepository, never()).remove(any());
  }
}
