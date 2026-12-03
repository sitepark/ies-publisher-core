package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.List;

/** Use case that reads the redirect groups of a site. */
public class GetRedirectGroups {

  private final AccessControl accessControl;
  private final RedirectGroupRepository groupRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param groupRepository provides the groups
   */
  @Inject
  public GetRedirectGroups(AccessControl accessControl, RedirectGroupRepository groupRepository) {
    this.accessControl = accessControl;
    this.groupRepository = groupRepository;
  }

  /**
   * Returns the groups of a site.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the groups, ordered by identifier
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   */
  public List<RedirectGroup> get(String siteId) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    return this.groupRepository.findBySite(siteId);
  }
}
