package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleCollisionException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.EntryAccess;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Use case that creates a redirect rule for an entry, for the editors of the entry. The rule
 * has an exact source, belongs to the site of the entry and never overwrites another rule.
 */
public class StoreEntryRedirectRule {

  /** The statuses an editor may choose for the rule of an entry. */
  public static final Set<RedirectStatus> STATUSES =
      EnumSet.of(RedirectStatus.ALIAS, RedirectStatus.MOVED_PERMANENTLY, RedirectStatus.FOUND);

  private final SiteRepository siteRepository;
  private final RedirectRuleRepository ruleRepository;
  private final RedirectPublisher publisher;
  private final EntryRuleRights rights;

  /**
   * Creates the use case.
   *
   * @param accessControl tells who may manage the redirects of a site
   * @param entryAccess checks the rights of the current user on the entry
   * @param siteRepository finds the site of the entry
   * @param ruleRepository checks collisions and stores the rule
   * @param publisher publishes the rules of the site again
   */
  @Inject
  public StoreEntryRedirectRule(
      AccessControl accessControl,
      EntryAccess entryAccess,
      SiteRepository siteRepository,
      RedirectRuleRepository ruleRepository,
      RedirectPublisher publisher) {
    this.siteRepository = siteRepository;
    this.ruleRepository = ruleRepository;
    this.publisher = publisher;
    this.rights = new EntryRuleRights(accessControl, entryAccess);
  }

  /**
   * Creates an active rule that redirects a source path to an entry.
   *
   * @param entryId the object identifier of the target entry
   * @param source the source path
   * @param status alias, 301 or 302
   * @param queryString the query string to append to the entry, or {@code null}
   * @return the identifier of the new rule
   * @throws InvalidRedirectRuleException if the entry lies in no site with redirects, the status
   *     is not allowed or the rule is invalid
   * @throws AccessDeniedException if the user may not change the entry or someone else locked it
   * @throws RedirectRuleCollisionException if an active rule of the site already uses the source
   */
  public String create(
      String entryId, String source, RedirectStatus status, @Nullable String queryString) {
    String siteId =
        this.siteRepository
            .findSiteOf(entryId)
            .orElseThrow(
                () ->
                    new InvalidRedirectRuleException(
                        "The entry does not belong to a site with redirects"));
    this.rights.checkWrite(entryId, siteId);
    if (!STATUSES.contains(status)) {
      throw new InvalidRedirectRuleException("Only alias, 301 and 302 are allowed for an entry");
    }
    RedirectRule rule =
        RedirectRule.builder()
            .siteId(siteId)
            .source(source)
            .matchType(RedirectMatchType.EXACT)
            .target(RedirectTarget.entry(entryId, queryString))
            .status(status)
            .build();
    List<RedirectRule> collisions =
        this.ruleRepository.findActiveBySource(siteId, rule.normalizedSource()).stream()
            .filter(rule::overlaps)
            .toList();
    if (!collisions.isEmpty()) {
      throw new RedirectRuleCollisionException(collisions);
    }
    String id = this.ruleRepository.create(rule);
    this.publisher.republish(siteId);
    return id;
  }
}
