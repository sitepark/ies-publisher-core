package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRuleFilter;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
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

  private static RedirectRule.Builder ruleBuilder(String id, String source) {
    return RedirectRule.builder()
        .id(id)
        .siteId("1")
        .source(source)
        .target(RedirectTarget.article("42"));
  }

  private static RedirectRuleFilter filter(
      String text,
      String groupId,
      boolean ungrouped,
      RedirectStatus status,
      RedirectMatchType matchType,
      Boolean active,
      int offset,
      int limit) {
    return new RedirectRuleFilter(
        text, groupId, ungrouped, status, matchType, active, offset, limit);
  }

  private List<String> findIds(RedirectRuleFilter filter) {
    return new GetRedirectRules(this.accessControl, this.ruleRepository)
        .find("1", filter).rules().stream().map(RedirectRule::id).toList();
  }

  private void givenRules() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(
            List.of(
                ruleBuilder("1", "/Alt/Seite").groupId("g1").build(),
                ruleBuilder("2", "/news")
                    .target(RedirectTarget.url("https://Example.org/Ziel"))
                    .status(RedirectStatus.FOUND)
                    .matchType(RedirectMatchType.PREFIX)
                    .build(),
                ruleBuilder("3", "/alt/anderes").active(false).build()));
  }

  @Test
  void testFindWithoutCriteriaReturnsAll() {
    givenRules();

    var page =
        new GetRedirectRules(this.accessControl, this.ruleRepository)
            .find("1", RedirectRuleFilter.all());

    assertThat(page.rules()).as("rules").hasSize(3);
  }

  @Test
  void testFindByTextIgnoresCaseInSource() {
    givenRules();

    assertThat(findIds(filter("ALT/", null, false, null, null, null, 0, 10)))
        .as("source")
        .containsExactly("1", "3");
  }

  @Test
  void testFindByTextIgnoresCaseInUrl() {
    givenRules();

    assertThat(findIds(filter("example.org", null, false, null, null, null, 0, 10)))
        .as("url")
        .containsExactly("2");
  }

  @Test
  void testFindByGroup() {
    givenRules();

    assertThat(findIds(filter(null, "g1", false, null, null, null, 0, 10)))
        .as("group")
        .containsExactly("1");
  }

  @Test
  void testFindUngrouped() {
    givenRules();

    assertThat(findIds(filter(null, null, true, null, null, null, 0, 10)))
        .as("ungrouped")
        .containsExactly("2", "3");
  }

  @Test
  void testFindByStatus() {
    givenRules();

    assertThat(findIds(filter(null, null, false, RedirectStatus.FOUND, null, null, 0, 10)))
        .as("status")
        .containsExactly("2");
  }

  @Test
  void testFindByMatchType() {
    givenRules();

    assertThat(findIds(filter(null, null, false, null, RedirectMatchType.PREFIX, null, 0, 10)))
        .as("match type")
        .containsExactly("2");
  }

  @Test
  void testFindDeactivated() {
    givenRules();

    assertThat(findIds(filter(null, null, false, null, null, false, 0, 10)))
        .as("deactivated")
        .containsExactly("3");
  }

  @Test
  void testFindReturnsRequestedPage() {
    givenRules();

    var page =
        new GetRedirectRules(this.accessControl, this.ruleRepository)
            .find("1", filter(null, null, false, null, null, null, 1, 1));

    assertThat(page.rules()).as("second page").extracting(RedirectRule::id).containsExactly("2");
  }

  @Test
  void testFindCountsTotalIndependentOfPaging() {
    givenRules();

    var page =
        new GetRedirectRules(this.accessControl, this.ruleRepository)
            .find("1", filter(null, null, false, null, null, null, 1, 1));

    assertThat(page.total()).as("total").isEqualTo(3);
  }

  @Test
  void testFindBeyondTheEndIsEmpty() {
    givenRules();

    var page =
        new GetRedirectRules(this.accessControl, this.ruleRepository)
            .find("1", filter(null, null, false, null, null, null, 9, 5));

    assertThat(page.rules()).as("beyond the end").isEmpty();
  }

  @Test
  void testFilterRejectsNegativeOffset() {
    assertThatThrownBy(() -> filter(null, null, false, null, null, null, -1, 10))
        .as("offset")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testFilterRejectsTooLargeLimit() {
    assertThatThrownBy(() -> filter(null, null, false, null, null, null, 0, 1001))
        .as("limit")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testFindAccessDenied() {
    var useCase = new GetRedirectRules(this.accessControl, this.ruleRepository);

    assertThatThrownBy(() -> useCase.find("2", RedirectRuleFilter.all()))
        .as("not allowed")
        .isInstanceOf(AccessDeniedException.class);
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
