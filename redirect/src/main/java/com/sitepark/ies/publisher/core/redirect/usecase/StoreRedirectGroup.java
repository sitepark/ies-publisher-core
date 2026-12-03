package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that creates or changes a redirect group. */
public class StoreRedirectGroup {

  private final AccessControl accessControl;
  private final RedirectPublisher publisher;
  private final SiteRepository siteRepository;
  private final RedirectGroupRepository groupRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param siteRepository checks that the site exists
   * @param groupRepository loads and stores the group
   */
  @Inject
  public StoreRedirectGroup(
      AccessControl accessControl,
      SiteRepository siteRepository,
      RedirectGroupRepository groupRepository,
      RedirectPublisher publisher) {
    this.publisher = publisher;
    this.accessControl = accessControl;
    this.siteRepository = siteRepository;
    this.groupRepository = groupRepository;
  }

  /**
   * Stores a group: creates it if it has no identifier, otherwise updates it.
   *
   * @param group the group to store
   * @return the identifier of the stored group
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   * @throws InvalidRedirectRuleException if the site does not exist or the group's site changes
   * @throws RedirectNotFoundException if the group to update does not exist
   */
  public String store(RedirectGroup group) {
    if (!this.accessControl.isAllowManageRedirects(group.siteId())) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    if (!this.siteRepository.exists(group.siteId())) {
      throw new InvalidRedirectRuleException("Unknown site " + group.siteId());
    }
    String id = group.id();
    if (id == null) {
      return this.groupRepository.create(group);
    }
    RedirectGroup existing =
        this.groupRepository
            .get(id)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect group " + id));
    if (!existing.siteId().equals(group.siteId())) {
      throw new InvalidRedirectRuleException("The site of a group cannot be changed");
    }
    this.groupRepository.update(group);
    this.publisher.republish(group.siteId());
    return id;
  }
}
