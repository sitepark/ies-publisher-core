package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GetRedirectReadTest {

  private AccessControl accessControl;
  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;

  private static RedirectRule rule() {
    return RedirectRule.builder()
        .id("5")
        .siteId("1")
        .source("/old")
        .target(RedirectTarget.article("42"))
        .build();
  }

  @BeforeEach
  void setUp() {
    this.accessControl = mock();
    this.ruleRepository = mock();
    this.groupRepository = mock();
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(true);
  }

  @Test
  void testRulesOfSite() {
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(rule()));

    assertThat(new GetRedirectRules(this.accessControl, this.ruleRepository).get("1"))
        .as("rules")
        .containsExactly(rule());
  }

  @Test
  void testRulesOfSiteAccessDenied() {
    var useCase = new GetRedirectRules(this.accessControl, this.ruleRepository);

    assertThatThrownBy(() -> useCase.get("2"))
        .as("not allowed")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void testRule() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule()));

    assertThat(new GetRedirectRule(this.accessControl, this.ruleRepository).get("5"))
        .as("rule")
        .isEqualTo(rule());
  }

  @Test
  void testUnknownRule() {
    when(this.ruleRepository.get("5")).thenReturn(Optional.empty());
    var useCase = new GetRedirectRule(this.accessControl, this.ruleRepository);

    assertThatThrownBy(() -> useCase.get("5"))
        .as("unknown rule")
        .isInstanceOf(RedirectNotFoundException.class);
  }

  @Test
  void testRuleAccessDenied() {
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(false);
    when(this.ruleRepository.get("5")).thenReturn(Optional.of(rule()));
    var useCase = new GetRedirectRule(this.accessControl, this.ruleRepository);

    assertThatThrownBy(() -> useCase.get("5"))
        .as("not allowed")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void testGroupsOfSite() {
    RedirectGroup group = RedirectGroup.builder().id("g").siteId("1").name("Campaign").build();
    when(this.groupRepository.findBySite("1")).thenReturn(List.of(group));

    assertThat(new GetRedirectGroups(this.accessControl, this.groupRepository).get("1"))
        .as("groups")
        .containsExactly(group);
  }

  @Test
  void testSourceTooLong() {
    var builder =
        RedirectRule.builder()
            .siteId("1")
            .source("/" + "a".repeat(RedirectRule.MAX_SOURCE_LENGTH))
            .target(RedirectTarget.article("42"));

    assertThatThrownBy(builder::build)
        .as("source of 501 characters")
        .isInstanceOf(
            com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException
                .class);
  }
}
