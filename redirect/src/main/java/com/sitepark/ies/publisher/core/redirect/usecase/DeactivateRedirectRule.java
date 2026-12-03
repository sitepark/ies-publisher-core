package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.time.Instant;

/** Use case that takes a redirect rule out of use without deleting it. */
public class DeactivateRedirectRule {

  private final AccessControl accessControl;
  private final RedirectPublisher publisher;
  private final RedirectRuleRepository ruleRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param ruleRepository loads and deactivates the rule
   */
  @Inject
  public DeactivateRedirectRule(
      AccessControl accessControl,
      RedirectRuleRepository ruleRepository,
      RedirectPublisher publisher) {
    this.publisher = publisher;
    this.accessControl = accessControl;
    this.ruleRepository = ruleRepository;
  }

  /**
   * Deactivates a rule; an already deactivated rule stays as it is.
   *
   * @param id the identifier of the rule
   * @throws RedirectNotFoundException if the rule does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of the rule's site
   */
  public void deactivate(String id) {
    RedirectRule rule =
        this.ruleRepository
            .get(id)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect rule " + id + " not found"));
    if (!this.accessControl.isAllowManageRedirects(rule.siteId())) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    if (rule.active()) {
      this.ruleRepository.deactivate(id, Instant.now());
      this.publisher.republish(rule.siteId());
    }
  }
}
