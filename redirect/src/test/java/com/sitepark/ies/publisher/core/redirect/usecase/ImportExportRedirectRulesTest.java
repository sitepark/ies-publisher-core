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
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectImportRow;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRuleFilter;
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
import org.mockito.ArgumentCaptor;

class ImportExportRedirectRulesTest {

  private static final String HEADER = "source;target;matchType;active\r\n";

  private AccessControl accessControl;
  private RedirectRuleRepository ruleRepository;
  private RedirectGroupRepository groupRepository;
  private RedirectPublisher publisher;
  private ImportRedirectRules importUseCase;

  private static RedirectRule stored(String id, String source, boolean active) {
    return RedirectRule.builder()
        .id(id)
        .siteId("1")
        .source(source)
        .target(RedirectTarget.article("42"))
        .active(active)
        .deactivatedSince(active ? null : Instant.parse("2026-01-01T00:00:00Z"))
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
    when(siteRepository.exists("1")).thenReturn(true);
    this.importUseCase =
        new ImportRedirectRules(
            this.accessControl,
            siteRepository,
            this.ruleRepository,
            this.groupRepository,
            this.publisher);
  }

  private RedirectImportResult run(String csv, boolean dryRun) {
    return this.importUseCase.importRules("1", csv, dryRun);
  }

  private RedirectImportOutcome outcomeOfRow(String csv, int index) {
    return run(csv, true).rows().get(index).outcome();
  }

  @Test
  void testImportCreatesEveryRow() {
    run(HEADER + "/a;/x;;\r\n/b;/y;;\r\n", false);

    verify(this.ruleRepository, times(2)).create(any());
  }

  @Test
  void testImportIsApplied() {
    assertThat(run(HEADER + "/a;/x;;\r\n", false).applied()).as("applied").isTrue();
  }

  @Test
  void testImportPublishesOnce() {
    run(HEADER + "/a;/x;;\r\n/b;/y;;\r\n", false);

    verify(this.publisher, times(1)).republish("1");
  }

  @Test
  void testDryRunWritesNothing() {
    run(HEADER + "/a;/x;;\r\n", true);

    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  void testDryRunDoesNotPublish() {
    run(HEADER + "/a;/x;;\r\n", true);

    verify(this.publisher, never()).republish(anyString());
  }

  @Test
  void testDryRunIsNotApplied() {
    assertThat(run(HEADER + "/a;/x;;\r\n", true).applied()).as("applied").isFalse();
  }

  @Test
  void testNothingToCreateDoesNotPublish() {
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(stored("7", "/a", true)));

    run(HEADER + "/a;/x;;\r\n", false);

    verify(this.publisher, never()).republish(anyString());
  }

  @Test
  void testInvalidRowDoesNotStopTheOthers() {
    run(HEADER + ";/x;;\r\n/b;/y;;\r\n", false);

    verify(this.ruleRepository, times(1)).create(any());
  }

  @Test
  void testInvalidRowIsReportedWithLineAndReason() {
    RedirectImportRow row = run(HEADER + "/a;/x;;\r\n/b;/y;;maybe\r\n", true).rows().get(1);

    assertThat(row)
        .as("second row")
        .extracting("line", "source", "outcome", "message")
        .containsExactly(
            3, "/b", RedirectImportOutcome.INVALID, "Invalid value 'maybe' for active");
  }

  @Test
  void testExistingActiveSourceIsSkipped() {
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(stored("7", "/a", true)));

    assertThat(outcomeOfRow(HEADER + "/A/;/x;;\r\n", 0))
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.EXISTS);
  }

  @Test
  void testExistingDeactivatedSourceIsSkipped() {
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(stored("7", "/a", false)));

    assertThat(outcomeOfRow(HEADER + "/a;/x;;\r\n", 0))
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.EXISTS);
  }

  @Test
  void testExistingSourceIsNotChanged() {
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(stored("7", "/a", true)));

    run(HEADER + "/a;/x;;\r\n", false);

    verify(this.ruleRepository, never()).update(any());
  }

  @Test
  void testRepeatedSourceInFileIsSkipped() {
    assertThat(outcomeOfRow(HEADER + "/a;/x;;\r\n/a/;/y;;\r\n", 1))
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.DUPLICATE);
  }

  @Test
  void testSkippedRowsAreListedWithReason() {
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(stored("7", "/a", true)));

    assertThat(run(HEADER + "/a;/x;;\r\n/b;/y;;\r\n", true).skipped())
        .as("skipped")
        .extracting(RedirectImportRow::message)
        .containsExactly("A rule with this source already exists");
  }

  private RedirectRule createdRule() {
    ArgumentCaptor<RedirectRule> created = ArgumentCaptor.forClass(RedirectRule.class);
    verify(this.ruleRepository).create(created.capture());
    return created.getValue();
  }

  @Test
  void testDeactivatedRowIsCreatedDeactivated() {
    run(HEADER + "/a;/x;;false\r\n", false);

    assertThat(createdRule().deactivatedSince()).as("deactivated since").isNotNull();
  }

  @Test
  void testPrefixRuleNeedsRight() {
    when(this.accessControl.isAllowPrefixRules()).thenReturn(false);

    assertThat(outcomeOfRow(HEADER + "/a;/x;prefix;\r\n", 0))
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.INVALID);
  }

  @Test
  void testGroupIsResolvedByName() {
    when(this.groupRepository.findBySite("1"))
        .thenReturn(List.of(RedirectGroup.builder().id("g1").siteId("1").name("Campaign").build()));

    assertThat(outcomeOfRow("source;target;group\r\n/a;/x;campaign\r\n", 0))
        .as("outcome")
        .isEqualTo(RedirectImportOutcome.CREATE);
  }

  @Test
  void testImportAccessDenied() {
    assertThatThrownBy(() -> this.importUseCase.importRules("2", HEADER, true))
        .as("denied")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  void testImportUnknownSite() {
    when(this.accessControl.isAllowManageRedirects("3")).thenReturn(true);

    assertThatThrownBy(() -> this.importUseCase.importRules("3", HEADER, true))
        .as("unknown site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  private String export() {
    return new ExportRedirectRules(this.accessControl, this.ruleRepository, this.groupRepository)
        .export("1");
  }

  @Test
  void testExportWritesRulesWithGroupNameAndActive() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(List.of(stored("7", "/a", true).toBuilder().groupId("g1").build()));
    when(this.groupRepository.findBySite("1"))
        .thenReturn(List.of(RedirectGroup.builder().id("g1").siteId("1").name("Campaign").build()));

    assertThat(export()).as("csv").endsWith("/a;exact;42;301;;;Campaign;true;\r\n");
  }

  @Test
  void testExportPrefersActiveRuleOfSource() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(List.of(stored("6", "/a", false), stored("7", "/A", true)));

    assertThat(export()).as("csv").doesNotContain(";false;\r\n");
  }

  @Test
  void testExportKeepsLatestDeactivatedRuleOfSource() {
    RedirectRule older = stored("6", "/a", false);
    RedirectRule newer =
        stored("7", "/a/", false).toBuilder()
            .deactivatedSince(Instant.parse("2026-06-01T00:00:00Z"))
            .build();
    when(this.ruleRepository.findBySite("1")).thenReturn(List.of(older, newer));

    assertThat(export().lines().skip(1).toList())
        .as("rows")
        .containsExactly("/a/;exact;42;301;;;;false;");
  }

  @Test
  void testReimportOfExportImportsNothing() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(List.of(stored("6", "/a", false), stored("7", "/b", true)));

    assertThat(run(export(), true).count(RedirectImportOutcome.CREATE)).as("created").isZero();
  }

  @Test
  void testExportAccessDenied() {
    var useCase =
        new ExportRedirectRules(this.accessControl, this.ruleRepository, this.groupRepository);

    assertThatThrownBy(() -> useCase.export("2"))
        .as("denied")
        .isInstanceOf(AccessDeniedException.class);
  }

  private ExportRedirectRules exportUseCase() {
    return new ExportRedirectRules(this.accessControl, this.ruleRepository, this.groupRepository);
  }

  @Test
  void testExportWithFilterWritesOnlyMatchingRules() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(List.of(stored("6", "/a", true), stored("7", "/b", false)));
    RedirectRuleFilter onlyActive =
        new RedirectRuleFilter(null, null, false, null, null, true, 0, 0);

    assertThat(exportUseCase().export("1", onlyActive).lines().skip(1).toList())
        .as("rows")
        .containsExactly("/a;exact;42;301;;;;true;");
  }

  @Test
  void testExportWithFilterIgnoresPaging() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(List.of(stored("6", "/a", true), stored("7", "/b", true)));
    RedirectRuleFilter firstPage =
        new RedirectRuleFilter(null, null, false, null, null, null, 0, 1);

    assertThat(exportUseCase().export("1", firstPage).lines().skip(1)).as("rows").hasSize(2);
  }

  @Test
  void testExportOfSelectionWritesOnlySelectedRules() {
    when(this.ruleRepository.findBySite("1"))
        .thenReturn(
            List.of(stored("6", "/a", true), stored("7", "/b", true), stored("8", "/c", true)));

    assertThat(exportUseCase().export("1", List.of("6", "8", "99")).lines().skip(1).toList())
        .as("rows")
        .containsExactly("/a;exact;42;301;;;;true;", "/c;exact;42;301;;;;true;");
  }

  @Test
  void testExportOfSelectionAccessDenied() {
    var useCase = exportUseCase();

    assertThatThrownBy(() -> useCase.export("2", List.of("6")))
        .as("denied")
        .isInstanceOf(AccessDeniedException.class);
  }
}
