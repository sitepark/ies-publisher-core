package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.value.EntryRedirectRules;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.EntryAccess;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that reads the redirect rules pointing to an entry, for the editors of the entry. */
public class GetEntryRedirectRules {

  private final EntryAccess entryAccess;
  private final SiteRepository siteRepository;
  private final RedirectRuleRepository ruleRepository;
  private final EntryRuleRights rights;

  /**
   * Creates the use case.
   *
   * @param accessControl tells who may manage the redirects of a site
   * @param entryAccess checks the rights of the current user on the entry
   * @param siteRepository finds the site of the entry
   * @param ruleRepository provides the rules
   */
  @Inject
  public GetEntryRedirectRules(
      AccessControl accessControl,
      EntryAccess entryAccess,
      SiteRepository siteRepository,
      RedirectRuleRepository ruleRepository) {
    this.entryAccess = entryAccess;
    this.siteRepository = siteRepository;
    this.ruleRepository = ruleRepository;
    this.rights = new EntryRuleRights(accessControl, entryAccess);
  }

  /**
   * Returns the rules that point to an entry, the site new rules would belong to and whether the
   * current user may change them.
   *
   * @param entryId the object identifier of the entry
   * @return the rules of the entry
   * @throws AccessDeniedException if the user may not see the entry
   */
  public EntryRedirectRules get(String entryId) {
    if (!this.entryAccess.isEntryReadable(entryId)) {
      throw new AccessDeniedException("Not allowed to read the entry");
    }
    String siteId = this.siteRepository.findSiteOf(entryId).orElse(null);
    boolean writable = siteId != null && this.rights.mayWrite(entryId, siteId);
    return new EntryRedirectRules(siteId, writable, this.ruleRepository.findByTargetEntry(entryId));
  }
}
