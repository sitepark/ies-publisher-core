package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleConflictException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChangeRedirectRulesTest {

  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;
  private RedirectPublisher publisher;
  private ChangeRedirectRules useCase;

  private static RedirectRule rule(String id, String siteId, boolean active, String groupId) {
    return RedirectRule.builder()
        .id(id)
        .siteId(siteId)
        .source("/old" + id)
        .target(RedirectTarget.article("42"))
        .active(active)
        .groupId(groupId)
        .build();
  }

  private void givenRule(RedirectRule rule) {
    when(this.ruleRepository.get(rule.id())).thenReturn(Optional.of(rule));
  }

  @BeforeEach
  void setUp() {
    AccessControl accessControl = mock();
    this.ruleRepository = mock();
    this.groupRepository = mock();
    this.publisher = mock();
    when(accessControl.isAllowManageRedirects("1")).thenReturn(true);
    when(accessControl.isAllowManageRedirects("2")).thenReturn(true);
    this.useCase =
        new ChangeRedirectRules(
            accessControl, this.ruleRepository, this.groupRepository, this.publisher);
  }

  @Test
  void testDeactivateChangesOnlyActiveRules() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("2", "1", false, null));

    this.useCase.deactivate(List.of("1", "2"));

    verify(this.ruleRepository, times(1)).deactivate(anyString(), any(Instant.class));
  }

  @Test
  void testDeactivateRepublishesEachSiteOnce() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("2", "1", true, null));
    givenRule(rule("3", "2", true, null));

    this.useCase.deactivate(List.of("1", "2", "3"));

    verify(this.publisher, times(1)).republish("1");
  }

  @Test
  void testDeactivateRepublishesSecondSite() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("3", "2", true, null));

    this.useCase.deactivate(List.of("1", "3"));

    verify(this.publisher, times(1)).republish("2");
  }

  @Test
  void testDuplicateIdsAreChangedOnce() {
    givenRule(rule("1", "1", true, null));

    this.useCase.delete(List.of("1", "1"));

    verify(this.ruleRepository, times(1)).remove("1");
  }

  @Test
  void testDeleteRemovesRules() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("2", "1", false, null));

    this.useCase.delete(List.of("1", "2"));

    verify(this.ruleRepository).remove("2");
  }

  private void deleteIgnoringErrors(List<String> ids) {
    assertThatThrownBy(() -> this.useCase.delete(ids)).as("rejected").isNotNull();
  }

  @Test
  void testMissingRuleIsReported() {
    givenRule(rule("1", "1", true, null));
    when(this.ruleRepository.get("9")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> this.useCase.delete(List.of("1", "9")))
        .as("missing")
        .isInstanceOf(RedirectNotFoundException.class);
  }

  @Test
  void testMissingRuleChangesNothing() {
    givenRule(rule("1", "1", true, null));
    when(this.ruleRepository.get("9")).thenReturn(Optional.empty());

    deleteIgnoringErrors(List.of("1", "9"));

    verify(this.ruleRepository, never()).remove(anyString());
  }

  @Test
  void testMissingRightIsReported() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("3", "3", true, null));

    assertThatThrownBy(() -> this.useCase.delete(List.of("1", "3")))
        .as("denied")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void testMissingRightChangesNothing() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("3", "3", true, null));

    deleteIgnoringErrors(List.of("1", "3"));

    verify(this.ruleRepository, never()).remove(anyString());
  }

  @Test
  void testMoveToGroupUpdatesRules() {
    givenRule(rule("1", "1", true, null));
    givenRule(rule("2", "1", true, "g1"));
    when(this.groupRepository.get("g1"))
        .thenReturn(
            Optional.of(RedirectGroup.builder().id("g1").siteId("1").name("Group").build()));
    when(this.ruleRepository.update(any())).thenReturn(true);

    this.useCase.moveToGroup(List.of("1", "2"), "g1");

    verify(this.ruleRepository, times(1)).update(any());
  }

  @Test
  void testMoveOutOfGroup() {
    givenRule(rule("1", "1", true, "g1"));
    when(this.ruleRepository.update(any())).thenReturn(true);

    this.useCase.moveToGroup(List.of("1"), null);

    verify(this.publisher).republish("1");
  }

  @Test
  void testMoveRepublishesMovedRulesAfterConflict() {
    givenRule(rule("1", "1", true, "g1"));
    givenRule(rule("2", "2", true, "g1"));
    when(this.ruleRepository.update(any())).thenReturn(true, false);

    assertThatThrownBy(() -> this.useCase.moveToGroup(List.of("1", "2"), null))
        .as("conflict")
        .isInstanceOf(RedirectRuleConflictException.class);
  }

  private void moveIgnoringErrors(List<String> ids) {
    assertThatThrownBy(() -> this.useCase.moveToGroup(ids, null)).as("rejected").isNotNull();
  }

  @Test
  void testMoveRepublishesSiteOfRulesMovedBeforeConflict() {
    givenRule(rule("1", "1", true, "g1"));
    givenRule(rule("2", "2", true, "g1"));
    when(this.ruleRepository.update(any())).thenReturn(true, false);

    moveIgnoringErrors(List.of("1", "2"));

    verify(this.publisher).republish("1");
  }

  @Test
  void testMoveToGroupOfAnotherSite() {
    givenRule(rule("1", "1", true, null));
    when(this.groupRepository.get("g2"))
        .thenReturn(
            Optional.of(RedirectGroup.builder().id("g2").siteId("2").name("Group").build()));

    assertThatThrownBy(() -> this.useCase.moveToGroup(List.of("1"), "g2"))
        .as("other site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testMoveToMissingGroup() {
    givenRule(rule("1", "1", true, null));
    when(this.groupRepository.get("g9")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> this.useCase.moveToGroup(List.of("1"), "g9"))
        .as("missing group")
        .isInstanceOf(RedirectNotFoundException.class);
  }
}
