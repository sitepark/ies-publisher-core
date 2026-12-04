package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRuleFilter;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRulePage;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.List;

/** Use case that reads the redirect rules of a site. */
public class GetRedirectRules {

  private final AccessControl accessControl;
  private final RedirectRuleRepository ruleRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param ruleRepository provides the rules
   */
  @Inject
  public GetRedirectRules(AccessControl accessControl, RedirectRuleRepository ruleRepository) {
    this.accessControl = accessControl;
    this.ruleRepository = ruleRepository;
  }

  /**
   * Returns all rules of a site, active and deactivated ones.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the rules, ordered by identifier
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public List<RedirectRule> get(String siteId) {
    this.check(siteId);
    return this.ruleRepository.findBySite(siteId);
  }

  /**
   * Returns one page of the rules of a site that match a filter.
   *
   * @param siteId the object identifier of the site or microsite
   * @param filter the criteria and the paging
   * @return the page with the total number of matching rules
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public RedirectRulePage find(String siteId, RedirectRuleFilter filter) {
    this.check(siteId);
    List<RedirectRule> matching =
        this.ruleRepository.findBySite(siteId).stream().filter(filter::matches).toList();
    int from = Math.min(filter.offset(), matching.size());
    int to = Math.min(from + filter.limit(), matching.size());
    return new RedirectRulePage(matching.subList(from, to), matching.size());
  }

  private void check(String siteId) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
  }
}
