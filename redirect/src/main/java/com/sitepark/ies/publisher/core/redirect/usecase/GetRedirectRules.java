package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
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

  private void check(String siteId) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
  }
}
