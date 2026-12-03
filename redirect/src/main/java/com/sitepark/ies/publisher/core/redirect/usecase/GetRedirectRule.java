package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that reads one redirect rule. */
public class GetRedirectRule {

  private final AccessControl accessControl;
  private final RedirectRuleRepository ruleRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param ruleRepository provides the rule
   */
  @Inject
  public GetRedirectRule(AccessControl accessControl, RedirectRuleRepository ruleRepository) {
    this.accessControl = accessControl;
    this.ruleRepository = ruleRepository;
  }

  /**
   * Returns a rule.
   *
   * @param id the identifier of the rule
   * @return the rule
   * @throws RedirectNotFoundException if the rule does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of the rule's site
   */
  public RedirectRule get(String id) {
    RedirectRule rule =
        this.ruleRepository
            .get(id)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect rule " + id + " not found"));
    if (!this.accessControl.isAllowManageRedirects(rule.siteId())) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    return rule;
  }
}
