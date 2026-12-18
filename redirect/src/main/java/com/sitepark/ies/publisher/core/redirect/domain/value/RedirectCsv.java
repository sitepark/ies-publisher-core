package com.sitepark.ies.publisher.core.redirect.domain.value;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/**
 * The CSV format of redirect rules: a header line, then one rule per line with the columns {@code
 * source;matchType;target;status;validFrom;validUntil;group;active;queryString}. The delimiter is a
 * semicolon;
 * a comma is accepted when reading. Fields containing the delimiter, quotes or line breaks are
 * enclosed in quotes; a field that a spreadsheet would take for a formula is written with a leading
 * apostrophe, which is removed again when reading.
 *
 * <p>Times are written as {@code yyyy-MM-dd HH:mm[:ss]} in the zone Europe/Berlin. When reading, an
 * ISO date, an ISO local date-time, a German date {@code dd.MM.yyyy[ HH:mm[:ss]]} (all in that
 * zone) or an ISO date-time with offset is accepted. A target consisting of digits only is an
 * article, anything else a URL. {@code active} is {@code true} or {@code false}; empty means
 * active. {@code queryString} is the query string appended to the URL of a target article; it is
 * optional, also as a column.
 */
@SuppressWarnings({"PMD.GodClass", "PMD.TooManyMethods"}) // one place for the whole file format
public final class RedirectCsv {

  /** The columns in the order they are written. */
  public static final List<String> COLUMNS =
      List.of(
          "source",
          "matchType",
          "target",
          "status",
          "validFrom",
          "validUntil",
          "group",
          "active",
          "queryString");

  /** The most rows a file may have. */
  public static final int MAX_ROWS = 5000;

  private static final String BOM = "﻿";
  private static final ZoneId ZONE = ZoneId.of("Europe/Berlin");
  private static final DateTimeFormatter MINUTES = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
  private static final DateTimeFormatter SECONDS =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
  private static final DateTimeFormatter GERMAN =
      new DateTimeFormatterBuilder()
          .appendPattern("d.M.uuuu[ H:mm[:ss]]")
          .parseDefaulting(ChronoField.HOUR_OF_DAY, 0)
          .parseDefaulting(ChronoField.MINUTE_OF_HOUR, 0)
          .toFormatter(Locale.ROOT)
          .withResolverStyle(ResolverStyle.STRICT);
  private static final String FORMULA_START = "=+-@\t\r";

  private RedirectCsv() {}

  /**
   * One data line of a file.
   *
   * @param line the line the record starts in, the header being line 1
   * @param values the values by column name
   */
  public record Row(int line, Map<String, String> values) {

    /**
     * Returns a value.
     *
     * @param column the name of the column
     * @return the trimmed value without a formula guard, empty if the line has none
     */
    public String get(String column) {
      String value = this.values.get(column);
      if (value == null) {
        return "";
      }
      String trimmed = value.trim();
      return isFormulaGuarded(trimmed) ? trimmed.substring(1) : trimmed;
    }
  }

  /**
   * Writes rules as CSV, starting with a byte order mark so that spreadsheets detect UTF-8.
   *
   * @param rules the rules to write
   * @param groupNames the names of the groups by identifier
   * @return the file content
   */
  public static String format(List<RedirectRule> rules, Map<String, String> groupNames) {
    StringBuilder out = new StringBuilder(BOM);
    out.append(String.join(";", COLUMNS)).append("\r\n");
    for (RedirectRule rule : rules) {
      String groupId = rule.groupId();
      List<String> fields =
          List.of(
              rule.source(),
              rule.matchType().name().toLowerCase(Locale.ROOT),
              targetOf(rule.target()),
              statusOf(rule.status()),
              timeOf(rule.validFrom()),
              timeOf(rule.validUntil()),
              groupId == null ? "" : groupNames.getOrDefault(groupId, ""),
              String.valueOf(rule.active()),
              Objects.toString(rule.target().queryString(), ""));
      out.append(String.join(";", fields.stream().map(RedirectCsv::quote).toList())).append("\r\n");
    }
    return out.toString();
  }

  /**
   * Reads a CSV file into records.
   *
   * @param csv the file content
   * @return the records, without empty lines
   * @throws InvalidRedirectRuleException if the file has no header, lacks the column {@code source}
   *     or {@code target}, has an unknown column, an unterminated quote or too many rows
   */
  public static List<Row> parse(String csv) {
    String content = csv.startsWith(BOM) ? csv.substring(1) : csv;
    List<List<String>> lines = new ArrayList<>();
    List<Integer> lineNumbers = new ArrayList<>();
    CsvTokenizer.split(content, lines, lineNumbers);
    if (lines.isEmpty()) {
      throw new InvalidRedirectRuleException("The file is empty");
    }
    List<String> header = checkedHeader(lines.get(0));
    if (lines.size() - 1 > MAX_ROWS) {
      throw new InvalidRedirectRuleException("The file has more than " + MAX_ROWS + " rows");
    }
    return IntStream.range(1, lines.size())
        .mapToObj(i -> new Row(lineNumbers.get(i), values(header, lines.get(i))))
        .toList();
  }

  private static List<String> checkedHeader(List<String> fields) {
    List<String> header = fields.stream().map(RedirectCsv::canonicalColumn).toList();
    for (String column : header) {
      if (!COLUMNS.contains(column)) {
        throw new InvalidRedirectRuleException("Unknown column '" + column + "'");
      }
    }
    for (String required : List.of("source", "target")) {
      if (!header.contains(required)) {
        throw new InvalidRedirectRuleException("Missing column '" + required + "'");
      }
    }
    return header;
  }

  private static Map<String, String> values(List<String> header, List<String> fields) {
    return IntStream.range(0, Math.min(header.size(), fields.size()))
        .boxed()
        .collect(Collectors.toUnmodifiableMap(header::get, fields::get, (first, second) -> first));
  }

  /**
   * Builds the rule of a record.
   *
   * @param record the record
   * @param siteId the site the rule belongs to
   * @param groupIds the identifiers of the groups by lower case name
   * @return the rule
   * @throws InvalidRedirectRuleException if the record is not a valid rule
   */
  public static RedirectRule toRule(Row record, String siteId, Map<String, String> groupIds) {
    String target = record.get("target");
    if (target.isEmpty()) {
      throw new InvalidRedirectRuleException("The target must not be empty");
    }
    String groupName = record.get("group");
    String groupId = null;
    if (!groupName.isEmpty()) {
      groupId = groupIds.get(groupName.toLowerCase(Locale.ROOT));
      if (groupId == null) {
        throw new InvalidRedirectRuleException("Unknown group '" + groupName + "'");
      }
    }
    try {
      return RedirectRule.builder()
          .siteId(siteId)
          .groupId(groupId)
          .source(record.get("source"))
          .matchType(matchTypeOf(record.get("matchType")))
          .target(targetFrom(target, record.get("queryString")))
          .status(statusFrom(record.get("status")))
          .validFrom(timeFrom(record.get("validFrom")))
          .validUntil(timeFrom(record.get("validUntil")))
          .active(activeFrom(record.get("active")))
          .build();
    } catch (IllegalArgumentException e) {
      throw invalid(Objects.toString(e.getMessage(), "Invalid rule"), e);
    }
  }

  private static RedirectTarget targetFrom(String target, String queryString) {
    if (target.chars().allMatch(Character::isDigit)) {
      return RedirectTarget.article(target, queryString);
    }
    if (!queryString.isEmpty()) {
      throw new InvalidRedirectRuleException("Only an article target can have a query string");
    }
    return RedirectTarget.url(target);
  }

  private static String canonicalColumn(String name) {
    String trimmed = name.trim();
    return COLUMNS.stream().filter(trimmed::equalsIgnoreCase).findFirst().orElse(trimmed);
  }

  private static RedirectMatchType matchTypeOf(String value) {
    if (value.isEmpty()) {
      return RedirectMatchType.EXACT;
    }
    try {
      return RedirectMatchType.valueOf(value.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw invalid("Unknown match type '" + value + "'", e);
    }
  }

  private static RedirectStatus statusFrom(String value) {
    if (value.isEmpty()) {
      return RedirectStatus.MOVED_PERMANENTLY;
    }
    for (RedirectStatus status : RedirectStatus.values()) {
      if (statusOf(status).equalsIgnoreCase(value)) {
        return status;
      }
    }
    throw new InvalidRedirectRuleException("Unknown status '" + value + "'");
  }

  private static boolean activeFrom(String value) {
    return switch (value.toLowerCase(Locale.ROOT)) {
      case "", "true" -> true;
      case "false" -> false;
      default -> throw new InvalidRedirectRuleException("Invalid value '" + value + "' for active");
    };
  }

  private static String statusOf(RedirectStatus status) {
    return status == RedirectStatus.ALIAS ? "alias" : String.valueOf(status.httpCode());
  }

  private static String targetOf(RedirectTarget target) {
    String url = target.url();
    return url != null ? url : String.valueOf(target.articleId());
  }

  private static String timeOf(@Nullable Instant time) {
    if (time == null) {
      return "";
    }
    ZonedDateTime local = time.atZone(ZONE);
    return (local.getSecond() == 0 ? MINUTES : SECONDS).format(local);
  }

  private static @Nullable Instant timeFrom(String value) {
    if (value.isEmpty()) {
      return null;
    }
    if (value.indexOf('.') > 0) {
      try {
        return LocalDateTime.parse(value, GERMAN).atZone(ZONE).toInstant();
      } catch (DateTimeParseException e) {
        throw invalid("Invalid date '" + value + "'", e);
      }
    }
    String iso = value.replace(' ', 'T');
    if (iso.length() == "yyyy-MM-dd".length()) {
      iso += "T00:00";
    }
    try {
      TemporalAccessor parsed =
          DateTimeFormatter.ISO_DATE_TIME.parseBest(iso, OffsetDateTime::from, LocalDateTime::from);
      return parsed instanceof OffsetDateTime offset
          ? offset.toInstant()
          : ((LocalDateTime) parsed).atZone(ZONE).toInstant();
    } catch (DateTimeParseException e) {
      throw invalid("Invalid date '" + value + "'", e);
    }
  }

  private static InvalidRedirectRuleException invalid(String message, Exception cause) {
    InvalidRedirectRuleException exception = new InvalidRedirectRuleException(message);
    exception.initCause(cause);
    return exception;
  }

  private static boolean isFormulaGuarded(String value) {
    return value.length() > 1
        && value.charAt(0) == '\''
        && FORMULA_START.indexOf(value.charAt(1)) >= 0;
  }

  private static String quote(String value) {
    boolean formula = !value.isEmpty() && FORMULA_START.indexOf(value.charAt(0)) >= 0;
    String field = formula ? "'" + value : value;
    boolean needsQuotes =
        field.contains(";")
            || field.contains("\"")
            || field.contains("\n")
            || field.contains("\r")
            || !field.equals(field.trim());
    return needsQuotes ? '"' + field.replace("\"", "\"\"") + '"' : field;
  }
}
