package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectCsv;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRuleFilter;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Use case that exports the redirect rules of a site as CSV, one row per source: its active rules,
 * or if it has none, its most recently deactivated rule.
 */
public class ExportRedirectRules {

  private static final Comparator<RedirectRule> LATEST_DEACTIVATED =
      Comparator.comparing(
          RedirectRule::deactivatedSince, Comparator.nullsFirst(Comparator.naturalOrder()));

  private final AccessControl accessControl;
  private final RedirectRuleRepository ruleRepository;
  private final RedirectGroupRepository groupRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param ruleRepository provides the rules
   * @param groupRepository provides the group names
   */
  @Inject
  public ExportRedirectRules(
      AccessControl accessControl,
      RedirectRuleRepository ruleRepository,
      RedirectGroupRepository groupRepository) {
    this.accessControl = accessControl;
    this.ruleRepository = ruleRepository;
    this.groupRepository = groupRepository;
  }

  /**
   * Exports the rules of a site, see {@link RedirectCsv} and the class description.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the CSV file content
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public String export(String siteId) {
    return this.export(siteId, rule -> true);
  }

  /**
   * Exports the rules of a site that match a filter; the paging of the filter is not considered.
   *
   * @param siteId the object identifier of the site or microsite
   * @param filter the criteria the exported rules must meet
   * @return the CSV file content
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public String export(String siteId, RedirectRuleFilter filter) {
    return this.export(siteId, (Predicate<RedirectRule>) filter::matches);
  }

  /**
   * Exports selected rules of a site; identifiers of other sites or unknown ones are ignored.
   *
   * @param siteId the object identifier of the site or microsite
   * @param ids the identifiers of the rules to export
   * @return the CSV file content
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public String export(String siteId, Collection<String> ids) {
    Set<String> selected = Set.copyOf(ids);
    return this.export(siteId, rule -> selected.contains(rule.id()));
  }

  private String export(String siteId, Predicate<RedirectRule> selection) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    Map<String, String> names =
        this.groupRepository.findBySite(siteId).stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    group -> Objects.requireNonNull(group.id()),
                    RedirectGroup::name,
                    (first, second) -> first));
    List<RedirectRule> rules =
        this.ruleRepository.findBySite(siteId).stream().filter(selection).toList();
    return RedirectCsv.format(oneRowPerSource(rules), names);
  }

  /**
   * Keeps the active rules of a source, or if it has none, its most recently deactivated rule. The
   * source is the key of the import, so older, overwritten rules are left out.
   */
  private static List<RedirectRule> oneRowPerSource(List<RedirectRule> rules) {
    Map<String, List<RedirectRule>> bySource =
        rules.stream()
            .collect(
                Collectors.groupingBy(
                    RedirectRule::normalizedSource, LinkedHashMap::new, Collectors.toList()));
    return bySource.values().stream()
        .flatMap(
            sameSource -> {
              List<RedirectRule> active = sameSource.stream().filter(RedirectRule::active).toList();
              return active.isEmpty()
                  ? sameSource.stream().max(LATEST_DEACTIVATED).stream()
                  : active.stream();
            })
        .toList();
  }
}
