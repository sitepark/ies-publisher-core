package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that takes a redirect rule out of use without deleting it. */
public class DeleteRedirectRule {

  private final AccessControl accessControl;
  private final RedirectPublisher publisher;
  private final RedirectRuleRepository ruleRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param ruleRepository loads and deletes the rule
   */
  @Inject
  public DeleteRedirectRule(
      AccessControl accessControl,
      RedirectRuleRepository ruleRepository,
      RedirectPublisher publisher) {
    this.publisher = publisher;
    this.accessControl = accessControl;
    this.ruleRepository = ruleRepository;
  }

  /**
   * Deletes a rule.
   *
   * @param id the identifier of the rule
   * @throws RedirectNotFoundException if the rule does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of the rule's site
   */
  public void delete(String id) {
    RedirectRule rule =
        this.ruleRepository
            .get(id)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect rule " + id + " not found"));
    if (!this.accessControl.isAllowManageRedirects(rule.siteId())) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    this.ruleRepository.remove(id);
    this.publisher.republish(rule.siteId());
  }
}
