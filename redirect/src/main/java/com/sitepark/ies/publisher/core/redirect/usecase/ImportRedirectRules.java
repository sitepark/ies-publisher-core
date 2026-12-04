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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Use case that imports redirect rules from CSV, see {@link RedirectCsv}. Every row is checked
 * against the active rules of the site and against the rows before it. The rules are written only
 * if no row fails and it is not a dry run; then the site is published once.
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
   * Checks and, unless it is a dry run and every row is fine, imports the rules of a file.
   *
   * @param siteId the object identifier of the site or microsite
   * @param csv the content of the file
   * @param dryRun whether to only report what the import would do
   * @param overwrite whether rules colliding with a row may be deactivated
   * @return the result of each row and whether the rules were written
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   * @throws InvalidRedirectRuleException if the site does not exist or the file is malformed as a
   *     whole
   */
  public RedirectImportResult importRules(
      String siteId, String csv, boolean dryRun, boolean overwrite) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    if (!this.siteRepository.exists(siteId)) {
      throw new InvalidRedirectRuleException("Unknown site " + siteId);
    }
    List<RedirectCsv.Row> records = RedirectCsv.parse(csv);
    Map<String, String> groupIds =
        this.groupRepository.findBySite(siteId).stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    group -> group.name().toLowerCase(Locale.ROOT),
                    group -> Objects.requireNonNull(group.id()),
                    (first, second) -> first));

    Plan plan = new Plan(this.ruleRepository.findActiveBySite(siteId));
    List<RedirectImportRow> rows = new ArrayList<>();
    for (RedirectCsv.Row record : records) {
      rows.add(this.plan(plan, record, siteId, groupIds, overwrite));
    }

    boolean failed = rows.stream().anyMatch(row -> row.outcome().isFailure());
    boolean apply = !dryRun && !failed;
    if (apply) {
      this.apply(plan, siteId);
    }
    return new RedirectImportResult(apply, rows);
  }

  private RedirectImportRow plan(
      Plan plan,
      RedirectCsv.Row record,
      String siteId,
      Map<String, String> groupIds,
      boolean overwrite) {
    String source = record.get("source");
    try {
      RedirectRule rule = RedirectCsv.toRule(record, siteId, groupIds);
      if (rule.matchType() == RedirectMatchType.PREFIX
          && !this.accessControl.isAllowPrefixRules()) {
        return failure(
            record, source, RedirectImportOutcome.INVALID, "Not allowed to create prefix rules");
      }
      List<RedirectRule> collisions = plan.collisions(rule);
      if (collisions.isEmpty()) {
        plan.add(rule);
        return new RedirectImportRow(record.line(), source, RedirectImportOutcome.CREATE, null);
      }
      if (!overwrite) {
        return failure(
            record, source, RedirectImportOutcome.COLLISION, "The source is already in use");
      }
      if (!this.accessControl.isAllowOverwriteRedirects()) {
        return failure(
            record,
            source,
            RedirectImportOutcome.INVALID,
            "Not allowed to overwrite redirect rules");
      }
      collisions.forEach(plan::remove);
      plan.add(rule);
      return new RedirectImportRow(record.line(), source, RedirectImportOutcome.OVERWRITE, null);
    } catch (InvalidRedirectRuleException e) {
      return failure(
          record,
          source,
          RedirectImportOutcome.INVALID,
          Objects.toString(e.getMessage(), "Invalid rule"));
    }
  }

  private static RedirectImportRow failure(
      RedirectCsv.Row record, String source, RedirectImportOutcome outcome, String message) {
    return new RedirectImportRow(record.line(), source, outcome, message);
  }

  private void apply(Plan plan, String siteId) {
    if (plan.writeTo(this.ruleRepository, Instant.now())) {
      this.publisher.republish(siteId);
    }
  }

  /** The active rules as they would be after the rows so far, and the changes to get there. */
  private static final class Plan {

    private final List<RedirectRule> active;
    private final List<RedirectRule> created = new ArrayList<>();
    private final Set<String> deactivated = new LinkedHashSet<>();

    Plan(List<RedirectRule> stored) {
      this.active = new ArrayList<>(stored);
    }

    List<RedirectRule> collisions(RedirectRule rule) {
      return this.active.stream()
          .filter(other -> other.normalizedSource().equals(rule.normalizedSource()))
          .filter(rule::overlaps)
          .toList();
    }

    void add(RedirectRule rule) {
      this.active.add(rule);
      this.created.add(rule);
    }

    /** Writes the changes and returns whether there were any. */
    boolean writeTo(RedirectRuleRepository repository, Instant now) {
      this.deactivated.forEach(id -> repository.deactivate(id, now));
      this.created.forEach(repository::create);
      return !this.deactivated.isEmpty() || !this.created.isEmpty();
    }

    void remove(RedirectRule rule) {
      this.active.remove(rule);
      if (rule.id() != null) {
        this.deactivated.add(rule.id());
      } else {
        this.created.remove(rule);
      }
    }
  }
}
