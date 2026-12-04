package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleConflictException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Use case that changes several redirect rules at once: deactivates, deletes or moves them to a
 * group. All rules are loaded and checked before the first one is changed, so a missing rule or a
 * missing right changes nothing. Each affected site is published again once.
 */
public class ChangeRedirectRules {

  private final AccessControl accessControl;
  private final RedirectPublisher publisher;
  private final RedirectRuleRepository ruleRepository;
  private final RedirectGroupRepository groupRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param ruleRepository loads and changes the rules
   * @param groupRepository checks the target group of a move
   * @param publisher publishes the changed sites
   */
  @Inject
  public ChangeRedirectRules(
      AccessControl accessControl,
      RedirectRuleRepository ruleRepository,
      RedirectGroupRepository groupRepository,
      RedirectPublisher publisher) {
    this.accessControl = accessControl;
    this.ruleRepository = ruleRepository;
    this.groupRepository = groupRepository;
    this.publisher = publisher;
  }

  /**
   * Deactivates rules; rules that are already deactivated stay as they are.
   *
   * @param ids the identifiers of the rules
   * @throws RedirectNotFoundException if a rule does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of a rule's site
   */
  public void deactivate(List<String> ids) {
    List<RedirectRule> rules = this.loadAll(ids);
    Instant now = Instant.now();
    Set<String> sites = new LinkedHashSet<>();
    for (RedirectRule rule : rules) {
      if (rule.active()) {
        this.ruleRepository.deactivate(Objects.requireNonNull(rule.id()), now);
        sites.add(rule.siteId());
      }
    }
    this.republish(sites);
  }

  /**
   * Deletes rules.
   *
   * @param ids the identifiers of the rules
   * @throws RedirectNotFoundException if a rule does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of a rule's site
   */
  public void delete(List<String> ids) {
    List<RedirectRule> rules = this.loadAll(ids);
    Set<String> sites = new LinkedHashSet<>();
    for (RedirectRule rule : rules) {
      this.ruleRepository.remove(Objects.requireNonNull(rule.id()));
      sites.add(rule.siteId());
    }
    this.republish(sites);
  }

  /**
   * Moves rules to a group or, with {@code null}, out of their group.
   *
   * @param ids the identifiers of the rules
   * @param groupId the identifier of the target group, or {@code null} for no group
   * @throws RedirectNotFoundException if a rule or the group does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of a rule's site
   * @throws InvalidRedirectRuleException if the group belongs to another site than a rule
   * @throws RedirectRuleConflictException if a rule was changed in the meantime; the rules moved
   *     before it stay moved
   */
  public void moveToGroup(List<String> ids, @Nullable String groupId) {
    List<RedirectRule> rules = this.loadAll(ids);
    if (groupId != null) {
      this.checkGroup(groupId, rules);
    }
    Set<String> sites = new LinkedHashSet<>();
    try {
      for (RedirectRule rule : rules) {
        if (Objects.equals(rule.groupId(), groupId)) {
          continue;
        }
        if (!this.ruleRepository.update(rule.toBuilder().groupId(groupId).build())) {
          throw new RedirectRuleConflictException(
              "The redirect rule " + rule.id() + " was changed by someone else");
        }
        sites.add(rule.siteId());
      }
    } finally {
      // rules moved before a conflict stay moved, their sites must show it
      this.republish(sites);
    }
  }

  private void checkGroup(String groupId, List<RedirectRule> rules) {
    var group =
        this.groupRepository
            .get(groupId)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect group " + groupId));
    for (RedirectRule rule : rules) {
      if (!group.siteId().equals(rule.siteId())) {
        throw new InvalidRedirectRuleException("The group belongs to another site");
      }
    }
  }

  private List<RedirectRule> loadAll(List<String> ids) {
    List<RedirectRule> rules =
        new LinkedHashSet<>(ids)
            .stream()
                .map(
                    id ->
                        this.ruleRepository
                            .get(id)
                            .orElseThrow(
                                () ->
                                    new RedirectNotFoundException(
                                        "Redirect rule " + id + " not found")))
                .toList();
    for (RedirectRule rule : rules) {
      if (!this.accessControl.isAllowManageRedirects(rule.siteId())) {
        throw new AccessDeniedException("Not allowed to manage the redirects of the site");
      }
    }
    return rules;
  }

  private void republish(Set<String> sites) {
    sites.forEach(this.publisher::republish);
  }
}
