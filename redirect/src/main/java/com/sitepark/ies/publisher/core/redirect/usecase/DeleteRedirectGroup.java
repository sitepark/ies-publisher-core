package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import com.sitepark.ies.publisher.core.redirect.domain.exception.AccessDeniedException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectGroupNotEmptyException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectGroupRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import jakarta.inject.Inject;

/** Use case that deletes an empty redirect group. */
public class DeleteRedirectGroup {

  private final AccessControl accessControl;
  private final RedirectGroupRepository groupRepository;
  private final RedirectRuleRepository ruleRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param groupRepository loads and deletes the group
   * @param ruleRepository tells whether the group still has rules
   */
  @Inject
  public DeleteRedirectGroup(
      AccessControl accessControl,
      RedirectGroupRepository groupRepository,
      RedirectRuleRepository ruleRepository) {
    this.accessControl = accessControl;
    this.groupRepository = groupRepository;
    this.ruleRepository = ruleRepository;
  }

  /**
   * Deletes a group.
   *
   * @param id the identifier of the group
   * @throws RedirectNotFoundException if the group does not exist
   * @throws AccessDeniedException if the user may not manage the redirects of the group's site
   * @throws RedirectGroupNotEmptyException if the group still has rules
   */
  public void delete(String id) {
    RedirectGroup group =
        this.groupRepository
            .get(id)
            .orElseThrow(() -> new RedirectNotFoundException("Redirect group " + id));
    if (!this.accessControl.isAllowManageRedirects(group.siteId())) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    if (this.ruleRepository.countByGroup(id) > 0) {
      throw new RedirectGroupNotEmptyException("The redirect group " + id + " still has rules");
    }
    this.groupRepository.remove(id);
  }
}
