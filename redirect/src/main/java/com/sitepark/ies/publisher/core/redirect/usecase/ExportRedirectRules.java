package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectCsv;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** Use case that exports the redirect rules of a site as CSV. */
public class ExportRedirectRules {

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
   * Exports all rules of a site, active and deactivated ones, see {@link RedirectCsv}.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the CSV file content
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public String export(String siteId) {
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
    return RedirectCsv.format(this.ruleRepository.findBySite(siteId), names);
  }
}
