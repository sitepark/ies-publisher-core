package com.sitepark.ies.publisher.core.redirect.port;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Persistence of redirect rules. */
public interface RedirectRuleRepository {

  /**
   * Returns a rule.
   *
   * @param id the identifier of the rule
   * @return the rule, or empty if it does not exist
   */
  Optional<RedirectRule> get(String id);

  /**
   * Returns the active rules of a site with the given normalized source.
   *
   * @param siteId the object identifier of the site or microsite
   * @param normalizedSource the normalized source, see {@link RedirectRule#normalizeSource}
   * @return the rules, ordered by identifier
   */
  List<RedirectRule> findActiveBySource(String siteId, String normalizedSource);

  /**
   * Returns the active rules of a site, whatever their validity.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the rules, ordered by identifier
   */
  List<RedirectRule> findActiveBySite(String siteId);

  /**
   * Returns all rules of a site, active and deactivated ones.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the rules, ordered by identifier
   */
  List<RedirectRule> findBySite(String siteId);

  /**
   * Returns all rules that point to an article, active and deactivated ones, of all sites.
   *
   * @param articleId the object identifier of the target article
   * @return the rules, ordered by identifier
   */
  List<RedirectRule> findByTargetArticle(String articleId);

  /**
   * Returns how many rules belong to a group.
   *
   * @param groupId the identifier of the group
   * @return the number of rules
   */
  int countByGroup(String groupId);

  /**
   * Stores a new rule with version 1.
   *
   * @param rule the rule; its identifier is ignored
   * @return the identifier assigned to the rule
   */
  String create(RedirectRule rule);

  /**
   * Updates a rule if its stored version equals the version of the given rule and increments the
   * version.
   *
   * @param rule the rule with the version it was loaded with
   * @return {@code false} if the rule does not exist or has another version now
   */
  boolean update(RedirectRule rule);

  /**
   * Deactivates a rule without deleting it.
   *
   * @param id the identifier of the rule
   * @param since the time of the deactivation
   */
  void deactivate(String id, Instant since);

  /**
   * Deletes a rule.
   *
   * @param id the identifier of the rule
   */
  void remove(String id);
}
