package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectCsv;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectImportOutcome;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectImportResult;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectImportRow;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * Use case that imports new redirect rules from CSV, see {@link RedirectCsv}. The normalized source
 * is the key: a row whose source the site already has, active or deactivated, is skipped, as is a
 * row repeating the source of an earlier row and an invalid row. All other rows are imported; the
 * result tells for every skipped row why. Existing rules are never changed. After an import that
 * created rules, the site is published once.
 */
public class ImportRedirectRules {

  private final AccessControl accessControl;
  private final SiteRepository siteRepository;
  private final RedirectRuleRepository ruleRepository;
  private final RedirectGroupRepository groupRepository;
  private final RedirectPublisher publisher;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param siteRepository checks that the site exists
   * @param ruleRepository loads and stores the rules
   * @param groupRepository resolves the group names
   * @param publisher publishes the site after the import
   */
  @Inject
  public ImportRedirectRules(
      AccessControl accessControl,
      SiteRepository siteRepository,
      RedirectRuleRepository ruleRepository,
      RedirectGroupRepository groupRepository,
      RedirectPublisher publisher) {
    this.accessControl = accessControl;
    this.siteRepository = siteRepository;
    this.ruleRepository = ruleRepository;
    this.groupRepository = groupRepository;
    this.publisher = publisher;
  }

  /**
   * Imports the new rules of a file, or with {@code dryRun} only reports what would be imported.
   *
   * @param siteId the object identifier of the site or microsite
   * @param csv the content of the file
   * @param dryRun whether to only report what the import would do
   * @return the result of each row and whether the rules were written
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   * @throws InvalidRedirectRuleException if the site does not exist or the file is malformed as a
   *     whole
   */
  public RedirectImportResult importRules(String siteId, String csv, boolean dryRun) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    if (!this.siteRepository.exists(siteId)) {
      throw new InvalidRedirectRuleException("Unknown site " + siteId);
    }
    List<RedirectCsv.Row> records = RedirectCsv.parse(csv);
    Map<String, String> groupIds = this.groupIdsByName(siteId);
    Set<String> stored =
        this.ruleRepository.findBySite(siteId).stream()
            .map(RedirectRule::normalizedSource)
            .collect(Collectors.toUnmodifiableSet());

    Set<String> inFile = new HashSet<>();
    List<RedirectRule> created = new ArrayList<>();
    List<RedirectImportRow> rows = new ArrayList<>();
    Instant now = Instant.now();
    for (RedirectCsv.Row record : records) {
      rows.add(this.importRow(record, siteId, groupIds, stored, inFile, created, now));
    }

    if (!dryRun && !created.isEmpty()) {
      created.forEach(this.ruleRepository::create);
      this.publisher.republish(siteId);
    }
    return new RedirectImportResult(!dryRun, rows);
  }

  private Map<String, String> groupIdsByName(String siteId) {
    return this.groupRepository.findBySite(siteId).stream()
        .collect(
            Collectors.toUnmodifiableMap(
                group -> group.name().toLowerCase(Locale.ROOT),
                group -> Objects.requireNonNull(group.id()),
                (first, second) -> first));
  }

  /** Checks one row and adds its rule to {@code created} if it is imported. */
  private RedirectImportRow importRow(
      RedirectCsv.Row record,
      String siteId,
      Map<String, String> groupIds,
      Set<String> stored,
      Set<String> inFile,
      List<RedirectRule> created,
      Instant now) {
    String source = record.get("source");
    try {
      RedirectRule rule = RedirectCsv.toRule(record, siteId, groupIds);
      RedirectImportOutcome outcome = this.outcome(rule, stored, inFile);
      if (outcome.isImported()) {
        created.add(rule.active() ? rule : rule.deactivate(now));
      }
      return new RedirectImportRow(record.line(), source, outcome, reason(outcome));
    } catch (InvalidRedirectRuleException e) {
      return new RedirectImportRow(
          record.line(),
          source,
          RedirectImportOutcome.INVALID,
          Objects.toString(e.getMessage(), "Invalid rule"));
    }
  }

  private RedirectImportOutcome outcome(RedirectRule rule, Set<String> stored, Set<String> inFile) {
    if (rule.matchType() == RedirectMatchType.PREFIX && !this.accessControl.isAllowPrefixRules()) {
      throw new InvalidRedirectRuleException("Not allowed to create prefix rules");
    }
    if (stored.contains(rule.normalizedSource())) {
      return RedirectImportOutcome.EXISTS;
    }
    if (!inFile.add(rule.normalizedSource())) {
      return RedirectImportOutcome.DUPLICATE;
    }
    return RedirectImportOutcome.CREATE;
  }

  private static @Nullable String reason(RedirectImportOutcome outcome) {
    return switch (outcome) {
      case EXISTS -> "A rule with this source already exists";
      case DUPLICATE -> "An earlier row of the file has the same source";
      case CREATE, INVALID -> null;
    };
  }
}
