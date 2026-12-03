package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Use case that determines the redirects of a site to write to its rule file: the active rules that
 * are valid at a point in time, and when that set changes next.
 *
 * <p>A temporary rule (302, 307) without a limit of its own takes the limit of its group.
 * Permanent redirects and aliases never expire with their group, so a permanent redirect does not
 * turn into a 404.
 *
 * <p>This is a system read for the publication, it checks no access rights.
 */
public class GetPublishableRedirectRules {

  private final RedirectRuleRepository ruleRepository;
  private final RedirectGroupRepository groupRepository;

  /**
   * Creates the use case.
   *
   * @param ruleRepository loads the rules of the site
   * @param groupRepository loads the groups of the rules
   */
  @Inject
  public GetPublishableRedirectRules(
      RedirectRuleRepository ruleRepository, RedirectGroupRepository groupRepository) {
    this.ruleRepository = ruleRepository;
    this.groupRepository = groupRepository;
  }

  /**
   * Determines the redirects of a site.
   *
   * @param siteId the object identifier of the site or microsite
   * @param now the point in time the redirects must be valid at
   * @return the valid redirects and the next change of the validity
   */
  public PublishableRedirectRules get(String siteId, Instant now) {
    @SuppressWarnings("PMD.UseConcurrentHashMap") // null marks a missing group
    Map<String, RedirectGroup> groups = new HashMap<>();
    List<PublishableRedirect> redirects = new ArrayList<>();
    Instant nextChange = null;

    for (RedirectRule rule : this.ruleRepository.findActiveBySite(siteId)) {
      RedirectGroup group = this.group(rule, groups);
      RedirectRule effective = this.withGroupLimits(rule, group);
      if (effective.isValidAt(now)) {
        redirects.add(
            new PublishableRedirect(
                rule.normalizedSource(),
                rule.matchType(),
                rule.status(),
                rule.target(),
                group == null ? null : group.name()));
      }
      nextChange = earlier(nextChange, boundaryAfter(effective.validFrom(), now));
      nextChange = earlier(nextChange, boundaryAfter(effective.validUntil(), now));
    }
    return new PublishableRedirectRules(redirects, nextChange);
  }

  private @Nullable RedirectGroup group(RedirectRule rule, Map<String, RedirectGroup> cache) {
    String groupId = rule.groupId();
    if (groupId == null) {
      return null;
    }
    return cache.computeIfAbsent(groupId, id -> this.groupRepository.get(id).orElse(null));
  }

  private RedirectRule withGroupLimits(RedirectRule rule, @Nullable RedirectGroup group) {
    if (group == null || !rule.status().isTemporary()) {
      return rule;
    }
    return rule.toBuilder()
        .validFrom(rule.validFrom() != null ? rule.validFrom() : group.validFrom())
        .validUntil(rule.validUntil() != null ? rule.validUntil() : group.validUntil())
        .build();
  }

  private static @Nullable Instant boundaryAfter(@Nullable Instant boundary, Instant now) {
    return boundary != null && boundary.isAfter(now) ? boundary : null;
  }

  private static @Nullable Instant earlier(@Nullable Instant a, @Nullable Instant b) {
    if (a == null) {
      return b;
    }
    return b == null || a.isBefore(b) ? a : b;
  }
}
