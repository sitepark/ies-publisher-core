package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.EntryAccess;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that deletes a redirect rule pointing to an entry, for the editors of the entry. */
public class DeleteEntryRedirectRule {

  private final RedirectRuleRepository ruleRepository;
  private final RedirectPublisher publisher;
  private final EntryRuleRights rights;

  /**
   * Creates the use case.
   *
   * @param accessControl tells who may manage the redirects of a site
   * @param entryAccess checks the rights of the current user on the entry
   * @param ruleRepository loads and deletes the rule
   * @param publisher publishes the rules of the site again
   */
  @Inject
  public DeleteEntryRedirectRule(
      AccessControl accessControl,
      EntryAccess entryAccess,
      RedirectRuleRepository ruleRepository,
      RedirectPublisher publisher) {
    this.ruleRepository = ruleRepository;
    this.publisher = publisher;
    this.rights = new EntryRuleRights(accessControl, entryAccess);
  }

  /**
   * Deletes a rule that points to an entry.
   *
   * @param entryId the object identifier of the entry the rule points to
   * @param id the identifier of the rule
   * @throws RedirectNotFoundException if the rule does not exist or points elsewhere
   * @throws AccessDeniedException if the user may not change the entry or someone else locked it
   */
  public void delete(String entryId, String id) {
    RedirectRule rule =
        this.ruleRepository
            .get(id)
            .filter(found -> entryId.equals(found.target().entryId()))
            .orElse(null);
    this.rights.checkWrite(entryId, rule == null ? null : rule.siteId());
    if (rule == null) {
      throw new RedirectNotFoundException("Redirect rule " + id + " not found");
    }
    this.ruleRepository.remove(id);
    this.publisher.republish(rule.siteId());
  }
}
