package com.sitepark.ies.publisher.core.redirect.domain.value;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RedirectCsvTest {

  private static final String HEADER = "source;target\r\n";

  private static RedirectCsv.Row onlyRecord(String csv) {
    return RedirectCsv.parse(csv).get(0);
  }

  @Test
  void testFormatStartsWithBomAndHeader() {
    assertThat(RedirectCsv.format(List.of(), Map.of()))
        .as("empty export")
        .isEqualTo(
            "﻿source;matchType;target;status;validFrom;validUntil;group;active;queryString\r\n");
  }

  @Test
  void testFormatWritesArticleTargetStatusGroupAndTimeInBerlin() {
    RedirectRule rule =
        RedirectRule.builder()
            .id("1")
            .groupId("g1")
            .siteId("1")
            .source("/old")
            .target(RedirectTarget.article("42"))
            .status(RedirectStatus.FOUND)
            .validFrom(Instant.parse("2026-12-04T09:00:00Z"))
            .build();

    assertThat(RedirectCsv.format(List.of(rule), Map.of("g1", "Campaign")))
        .as("row")
        .endsWith("/old;exact;42;302;2026-12-04 10:00;;Campaign;true;\r\n");
  }

  @Test
  void testFormatQuotesFieldsWithDelimiterAndQuotes() {
    RedirectRule rule =
        RedirectRule.builder()
            .siteId("1")
            .source("/a")
            .target(RedirectTarget.url("https://x.org/?a=1;b=\"2\""))
            .build();

    assertThat(RedirectCsv.format(List.of(rule), Map.of()))
        .as("quoted")
        .contains("\"https://x.org/?a=1;b=\"\"2\"\"\"");
  }

  @Test
  void testParseReadsWrittenFile() {
    RedirectRule rule =
        RedirectRule.builder()
            .siteId("1")
            .source("/a;b")
            .target(RedirectTarget.url("https://x.org/?q=\"1\""))
            .build();

    RedirectCsv.Row record = onlyRecord(RedirectCsv.format(List.of(rule), Map.of()));

    assertThat(RedirectCsv.toRule(record, "1", Map.of()))
        .as("round trip")
        .usingRecursiveComparison()
        .isEqualTo(rule);
  }

  @Test
  void testFormatWritesSecondsOnlyIfSet() {
    RedirectRule rule =
        RedirectRule.builder()
            .siteId("1")
            .source("/a")
            .target(RedirectTarget.article("42"))
            .status(RedirectStatus.FOUND)
            .validUntil(Instant.parse("2026-12-04T09:00:30Z"))
            .build();

    assertThat(RedirectCsv.format(List.of(rule), Map.of()))
        .as("seconds")
        .contains(";2026-12-04 10:00:30;");
  }

  @Test
  void testFormatGuardsFormulas() {
    RedirectRule rule =
        RedirectRule.builder()
            .groupId("g1")
            .siteId("1")
            .source("/a")
            .target(RedirectTarget.article("42"))
            .build();

    assertThat(RedirectCsv.format(List.of(rule), Map.of("g1", "=HYPERLINK(1)")))
        .as("guarded")
        .contains(";'=HYPERLINK(1);");
  }

  @Test
  void testParseRemovesFormulaGuard() {
    assertThat(onlyRecord("source;target;group\r\n/a;/b;'=x\r\n").get("group"))
        .as("group")
        .isEqualTo("=x");
  }

  @Test
  void testParseKeepsApostropheBeforeOrdinaryText() {
    assertThat(onlyRecord("source;target;group\r\n/a;/b;'x\r\n").get("group"))
        .as("group")
        .isEqualTo("'x");
  }

  @Test
  void testToRuleParsesGermanDateTime() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;status;validUntil\r\n/a;/b;302;01.07.2026 12:30\r\n"),
            "1",
            Map.of());

    assertThat(rule.validUntil()).as("until").isEqualTo(Instant.parse("2026-07-01T10:30:00Z"));
  }

  @Test
  void testToRuleParsesGermanDateWithoutLeadingZeros() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;status;validFrom\r\n/a;/b;302;5.1.2026\r\n"), "1", Map.of());

    assertThat(rule.validFrom()).as("from").isEqualTo(Instant.parse("2026-01-04T23:00:00Z"));
  }

  @Test
  void testToRuleRejectsImpossibleGermanDate() {
    RedirectCsv.Row record =
        onlyRecord("source;target;status;validFrom\r\n/a;/b;302;31.02.2026\r\n");

    assertThatThrownBy(() -> RedirectCsv.toRule(record, "1", Map.of()))
        .as("31 February")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleReadsDeactivated() {
    RedirectRule rule =
        RedirectCsv.toRule(onlyRecord("source;target;active\r\n/a;/b;FALSE\r\n"), "1", Map.of());

    assertThat(rule.active()).as("active").isFalse();
  }

  @Test
  void testParseAcceptsCommaDelimiter() {
    assertThat(onlyRecord("source,target\n/a,/b\n").get("target")).as("target").isEqualTo("/b");
  }

  @Test
  void testParseIgnoresCaseOfColumnsAndEmptyLines() {
    assertThat(RedirectCsv.parse("SOURCE;Target\r\n\r\n/a;/b\r\n")).as("records").hasSize(1);
  }

  @Test
  void testParseCountsLinesAcrossQuotedLineBreaks() {
    var records = RedirectCsv.parse(HEADER + "\"/a\nb\";/x\r\n/c;/d\r\n");

    assertThat(records.get(1).line()).as("line of second record").isEqualTo(4);
  }

  @Test
  void testParseRejectsMissingColumn() {
    assertThatThrownBy(() -> RedirectCsv.parse("source;status\r\n/a;301\r\n"))
        .as("missing target")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testParseRejectsUnknownColumn() {
    assertThatThrownBy(() -> RedirectCsv.parse("source;target;color\r\n"))
        .as("unknown column")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testParseRejectsUnterminatedQuote() {
    assertThatThrownBy(() -> RedirectCsv.parse(HEADER + "\"/a;/b\r\n"))
        .as("unterminated")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testParseRejectsEmptyFile() {
    assertThatThrownBy(() -> RedirectCsv.parse("﻿"))
        .as("empty")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleDefaultsToExactPermanent() {
    RedirectRule rule = RedirectCsv.toRule(onlyRecord(HEADER + "/a;/b\r\n"), "1", Map.of());

    assertThat(rule.status()).as("status").isEqualTo(RedirectStatus.MOVED_PERMANENTLY);
  }

  @Test
  void testToRuleTreatsDigitsAsArticle() {
    RedirectRule rule = RedirectCsv.toRule(onlyRecord(HEADER + "/a;42\r\n"), "1", Map.of());

    assertThat(rule.target()).as("target").isEqualTo(RedirectTarget.article("42"));
  }

  @Test
  void testFormatWritesQueryStringOfArticle() {
    RedirectRule rule =
        RedirectRule.builder()
            .siteId("1")
            .source("/short")
            .target(RedirectTarget.article("42", "tab=2&lang=de"))
            .status(RedirectStatus.ALIAS)
            .build();

    assertThat(RedirectCsv.format(List.of(rule), Map.of()))
        .as("row")
        .endsWith("/short;exact;42;alias;;;;true;tab=2&lang=de\r\n");
  }

  @Test
  void testParseReadsWrittenQueryString() {
    RedirectRule rule =
        RedirectRule.builder()
            .siteId("1")
            .source("/short")
            .target(RedirectTarget.article("42", "a=1;b=2"))
            .build();

    RedirectCsv.Row record = onlyRecord(RedirectCsv.format(List.of(rule), Map.of()));

    assertThat(RedirectCsv.toRule(record, "1", Map.of()).target())
        .as("round trip")
        .isEqualTo(rule.target());
  }

  @Test
  void testToRuleRemovesLeadingQuestionMarkOfQueryString() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;queryString\r\n/a;42;?x=1\r\n"), "1", Map.of());

    assertThat(rule.target()).as("target").isEqualTo(RedirectTarget.article("42", "x=1"));
  }

  @Test
  void testToRuleTreatsEmptyQueryStringAsNone() {
    RedirectRule rule =
        RedirectCsv.toRule(onlyRecord("source;target;queryString\r\n/a;42;\r\n"), "1", Map.of());

    assertThat(rule.target().queryString()).as("query string").isNull();
  }

  @Test
  void testToRuleRejectsQueryStringForUrl() {
    assertThatThrownBy(
            () ->
                RedirectCsv.toRule(
                    onlyRecord("source;target;queryString\r\n/a;/b;x=1\r\n"), "1", Map.of()))
        .as("query string for a URL")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleParsesAliasAndPrefix() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;status;matchType\r\n/a;42;alias;PREFIX\r\n"), "1", Map.of());

    assertThat(rule.matchType()).as("match type").isEqualTo(RedirectMatchType.PREFIX);
  }

  @Test
  void testToRuleRejectsAliasToUrl() {
    assertThatThrownBy(
            () ->
                RedirectCsv.toRule(
                    onlyRecord("source;target;status\r\n/a;/b;alias\r\n"), "1", Map.of()))
        .as("alias to a URL")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleParsesLocalTimeInBerlin() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;status;validUntil\r\n/a;/b;302;2026-07-01 12:30\r\n"),
            "1",
            Map.of());

    assertThat(rule.validUntil()).as("until").isEqualTo(Instant.parse("2026-07-01T10:30:00Z"));
  }

  @Test
  void testToRuleParsesDateOnlyAsStartOfDay() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;status;validFrom\r\n/a;/b;302;2026-01-15\r\n"),
            "1",
            Map.of());

    assertThat(rule.validFrom()).as("from").isEqualTo(Instant.parse("2026-01-14T23:00:00Z"));
  }

  @Test
  void testToRuleParsesOffsetTime() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;status;validFrom\r\n/a;/b;302;2026-01-15T10:00:00Z\r\n"),
            "1",
            Map.of());

    assertThat(rule.validFrom()).as("from").isEqualTo(Instant.parse("2026-01-15T10:00:00Z"));
  }

  @Test
  void testToRuleResolvesGroupByNameIgnoringCase() {
    RedirectRule rule =
        RedirectCsv.toRule(
            onlyRecord("source;target;group\r\n/a;/b;CAMPAIGN\r\n"), "1", Map.of("campaign", "g1"));

    assertThat(rule.groupId()).as("group").isEqualTo("g1");
  }

  @Test
  void testToRuleRejectsUnknownGroup() {
    RedirectCsv.Row record = onlyRecord("source;target;group\r\n/a;/b;nope\r\n");

    assertThatThrownBy(() -> RedirectCsv.toRule(record, "1", Map.of()))
        .as("unknown group")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleRejectsUnknownStatus() {
    RedirectCsv.Row record = onlyRecord("source;target;status\r\n/a;/b;999\r\n");

    assertThatThrownBy(() -> RedirectCsv.toRule(record, "1", Map.of()))
        .as("unknown status")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleRejectsInvalidDate() {
    RedirectCsv.Row record = onlyRecord("source;target;status;validFrom\r\n/a;/b;302;soon\r\n");

    assertThatThrownBy(() -> RedirectCsv.toRule(record, "1", Map.of()))
        .as("invalid date")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testToRuleRejectsMissingSource() {
    RedirectCsv.Row record = onlyRecord(HEADER + ";/b\r\n");

    assertThatThrownBy(() -> RedirectCsv.toRule(record, "1", Map.of()))
        .as("missing source")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }
}
