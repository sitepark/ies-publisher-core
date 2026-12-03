package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleCollisionException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleConflictException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Use case that creates or changes a redirect rule. A rule whose source is already used by an
 * active rule of the same site with an overlapping validity is rejected, unless the user may
 * overwrite: then the existing rules are deactivated.
 */
public class StoreRedirectRule {

  private final AccessControl accessControl;
  private final RedirectPublisher publisher;
  private final SiteRepository siteRepository;
  private final RedirectRuleRepository ruleRepository;
  private final RedirectGroupRepository groupRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param siteRepository checks that the site exists
   * @param ruleRepository loads and stores the rules
   * @param groupRepository checks that the group exists
   */
  @Inject
  public StoreRedirectRule(
      AccessControl accessControl,
      SiteRepository siteRepository,
      RedirectRuleRepository ruleRepository,
      RedirectGroupRepository groupRepository,
      RedirectPublisher publisher) {
    this.publisher = publisher;
    this.accessControl = accessControl;
    this.siteRepository = siteRepository;
    this.ruleRepository = ruleRepository;
    this.groupRepository = groupRepository;
  }

  /**
   * Stores a rule: creates it if it has no identifier, otherwise updates it.
   *
   * @param rule the rule to store; for an update with the version it was loaded with
   * @param overwrite whether rules colliding with this one may be deactivated
   * @return the identifier of the stored rule
   * @throws AccessDeniedException if the user may not manage the site's redirects, create prefix
   *     rules or overwrite
   * @throws InvalidRedirectRuleException if the site or group does not exist or the site changes
   * @throws RedirectNotFoundException if the rule to update does not exist
   * @throws RedirectRuleConflictException if the rule was changed since it was loaded
   * @throws RedirectRuleCollisionException if rules collide and {@code overwrite} is not set
   */
  public String store(RedirectRule rule, boolean overwrite) {

    this.validate(rule);

    String ruleId = rule.id();
    RedirectRule existing = ruleId == null ? null : this.load(ruleId);
    if (existing != null) {
      this.checkUpdatable(existing, rule);
    }

    if (rule.active()) {
      this.resolveCollisions(rule, overwrite);
    }

    if (existing == null) {
      String id = this.ruleRepository.create(rule);
      this.publisher.republish(rule.siteId());
      return id;
    }
    if (!this.ruleRepository.update(rule)) {
      throw new RedirectRuleConflictException(
          "The redirect rule " + rule.id() + " was changed by someone else");
    }
    this.publisher.republish(rule.siteId());
    return Objects.requireNonNull(ruleId);
  }

  private void checkUpdatable(RedirectRule existing, RedirectRule rule) {
    if (!existing.siteId().equals(rule.siteId())) {
      throw new InvalidRedirectRuleException("The site of a rule cannot be changed");
    }
    if (existing.version() != rule.version()) {
      throw new RedirectRuleConflictException(
          "The redirect rule " + rule.id() + " was changed by someone else");
    }
  }

  private void validate(RedirectRule rule) {
    if (!this.accessControl.isAllowManageRedirects(rule.siteId())) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    if (rule.matchType() == RedirectMatchType.PREFIX && !this.accessControl.isAllowPrefixRules()) {
      throw new AccessDeniedException("Not allowed to create prefix rules");
    }
    if (!this.siteRepository.exists(rule.siteId())) {
      throw new InvalidRedirectRuleException("Unknown site " + rule.siteId());
    }
    this.checkGroup(rule);
  }

  private RedirectRule load(String id) {
    return this.ruleRepository
        .get(id)
        .orElseThrow(() -> new RedirectNotFoundException("Redirect rule " + id + " not found"));
  }

  private void checkGroup(RedirectRule rule) {
    String groupId = rule.groupId();
    if (groupId == null) {
      return;
    }
    var group =
        this.groupRepository
            .get(groupId)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect group " + groupId));
    if (!group.siteId().equals(rule.siteId())) {
      throw new InvalidRedirectRuleException("The group belongs to another site");
    }
  }

  private void resolveCollisions(RedirectRule rule, boolean overwrite) {
    List<RedirectRule> collisions =
        this.ruleRepository.findActiveBySource(rule.siteId(), rule.normalizedSource()).stream()
            .filter(other -> !Objects.equals(other.id(), rule.id()))
            .filter(rule::overlaps)
            .toList();
    if (collisions.isEmpty()) {
      return;
    }
    if (!overwrite) {
      throw new RedirectRuleCollisionException(collisions);
    }
    if (!this.accessControl.isAllowOverwriteRedirects()) {
      throw new AccessDeniedException("Not allowed to overwrite redirect rules");
    }
    Instant now = Instant.now();
    for (RedirectRule collision : collisions) {
      this.ruleRepository.deactivate(Objects.requireNonNull(collision.id()), now);
    }
  }
}
