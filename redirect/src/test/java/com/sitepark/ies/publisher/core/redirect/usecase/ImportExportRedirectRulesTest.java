package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectImportOutcome;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectImportResult;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ImportExportRedirectRulesTest {

  private static final String HEADER = "source;target;matchType\r\n";

  private AccessControl accessControl;
  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;
  private RedirectPublisher publisher;
  private ImportRedirectRules importUseCase;

  private static RedirectRule existing(String id, String source) {
    return RedirectRule.builder()
        .id(id)
        .siteId("1")
        .source(source)
        .target(RedirectTarget.article("42"))
        .build();
  }

  @BeforeEach
  void setUp() {
    this.accessControl = mock();
    SiteRepository siteRepository = mock();
    this.ruleRepository = mock();
    this.groupRepository = mock();
    this.publisher = mock();
    when(this.accessControl.isAllowManageRedirects("1")).thenReturn(true);
    when(this.accessControl.isAllowPrefixRules()).thenReturn(true);
    when(this.accessControl.isAllowOverwriteRedirects()).thenReturn(true);
    when(siteRepository.exists("1")).thenReturn(true);
    this.importUseCase =
        new ImportRedirectRules(
            this.accessControl,
            siteRepository,
            this.ruleRepository,
            this.groupRepository,
            this.publisher);
  }

  private RedirectImportResult run(String csv, boolean dryRun, boolean overwrite) {
    return this.importUseCase.importRules("1", csv, dryRun, overwrite);
  }

  @Test
  void testImportCreatesRulesAndPublishesOnce() {
    var result = run(HEADER + "/a;/x;\r\n/b;/y;\r\n", false, false);

    assertThat(result.applied()).as("applied").isTrue();
  }

  @Test
  void testImportCreatesEveryRow() {
    run(HEADER + "/a;/x;\r\n/b;/y;\r\n", false, false);

    verify(this.ruleRepository, times(2)).create(any());
  }

  @Test
  void testImportPublishesOnce() {
    run(HEADER + "/a;/x;\r\n/b;/y;\r\n", false, false);

    verify(this.publisher, times(1)).republish("1");
  }

  @Test
  void testDryRunWritesNothing() {
    run(HEADER + "/a;/x;\r\n", true, false);

    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  void testDryRunDoesNotPublish() {
    run(HEADER + "/a;/x;\r\n", true, false);

    verify(this.publisher, never()).republish(anyString());
  }

  @Test
  void testFailedRowPreventsEveryWrite() {
    run(HEADER + "/a;/x;\r\n;/y;\r\n", false, false);

    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  void testFailedRowIsNotApplied() {
    var result = run(HEADER + "/a;/x;\r\n;/y;\r\n", false, false);

    assertThat(result.applied()).as("applied").isFalse();
  }

  @Test
  void testInvalidRowIsReportedWithLine() {
    var result = run(HEADER + "/a;/x;\r\n;/y;\r\n", true, false);

    assertThat(result.rows().get(1))
        .as("second row")
        .extracting("line", "outcome")
        .containsExactly(3, RedirectImportOutcome.INVALID);
  }

  @Test
  void testCollisionWithStoredRuleFailsWithoutOverwrite() {
    when(this.ruleRepository.findActiveBySite("1")).thenReturn(List.of(existing("7", "/a")));

    var result = run(HEADER + "/A/;/x;\r\n", true, false);

    assertThat(result.rows().get(0).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.COLLISION);
  }

  @Test
  void testCollisionWithEarlierRowOfTheFileFails() {
    var result = run(HEADER + "/a;/x;\r\n/a;/y;\r\n", true, false);

    assertThat(result.rows().get(1).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.COLLISION);
  }

  @Test
  void testOverwriteDeactivatesStoredRule() {
    when(this.ruleRepository.findActiveBySite("1")).thenReturn(List.of(existing("7", "/a")));

    var result = run(HEADER + "/a;/x;\r\n", false, true);

    assertThat(result.rows().get(0).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.OVERWRITE);
    verify(this.ruleRepository)
        .deactivate(org.mockito.ArgumentMatchers.eq("7"), any(Instant.class));
  }

  @Test
  void testOverwriteIsReportedAsOverwrite() {
    when(this.ruleRepository.findActiveBySite("1")).thenReturn(List.of(existing("7", "/a")));

    var result = run(HEADER + "/a;/x;\r\n", true, true);

    assertThat(result.rows().get(0).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.OVERWRITE);
  }

  @Test
  void testOverwriteOfEarlierRowCreatesOnlyTheLaterOne() {
    run(HEADER + "/a;/x;\r\n/a;/y;\r\n", false, true);

    verify(this.ruleRepository, times(1)).create(any());
  }

  @Test
  void testOverwriteNeedsRight() {
    when(this.accessControl.isAllowOverwriteRedirects()).thenReturn(false);
    when(this.ruleRepository.findActiveBySite("1")).thenReturn(List.of(existing("7", "/a")));

    var result = run(HEADER + "/a;/x;\r\n", true, true);

    assertThat(result.rows().get(0).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.INVALID);
  }

  @Test
  void testPrefixRuleNeedsRight() {
    when(this.accessControl.isAllowPrefixRules()).thenReturn(false);

    var result = run(HEADER + "/a;/x;prefix\r\n", true, false);

    assertThat(result.rows().get(0).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.INVALID);
  }

  @Test
  void testGroupIsResolvedByName() {
    when(this.groupRepository.findBySite("1"))
        .thenReturn(List.of(RedirectGroup.builder().id("g1").siteId("1").name("Campaign").build()));

    var result = run("source;target;group\r\n/a;/x;campaign\r\n", true, false);

    assertThat(result.rows().get(0).outcome())
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.CREATE);
  }

  @Test
  void testImportAccessDenied() {
    assertThatThrownBy(() -> this.importUseCase.importRules("2", HEADER, true, false))
        .as("denied")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void testImportUnknownSite() {
    when(this.accessControl.isAllowManageRedirects("3")).thenReturn(true);

    assertThatThrownBy(() -> this.importUseCase.importRules("3", HEADER, true, false))
        .as("unknown site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testExportWritesRulesWithGroupName() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(List.of(existing("7", "/a").toBuilder().groupId("g1").build()));
    when(this.groupRepository.findBySite("1"))
        .thenReturn(List.of(RedirectGroup.builder().id("g1").siteId("1").name("Campaign").build()));

    assertThat(
            new ExportRedirectRules(this.accessControl, this.ruleRepository, this.groupRepository)
                .export("1"))
        .as("csv")
        .endsWith("/a;exact;42;301;;;Campaign\r\n");
  }

  @Test
  void testExportAccessDenied() {
    var useCase =
        new ExportRedirectRules(this.accessControl, this.ruleRepository, this.groupRepository);

    assertThatThrownBy(() -> useCase.export("2"))
        .as("denied")
        .isInstanceOf(AccessDeniedException.class);
  }
}
