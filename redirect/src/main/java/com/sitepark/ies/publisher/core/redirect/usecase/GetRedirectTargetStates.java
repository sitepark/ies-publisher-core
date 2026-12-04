package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRuleFilter;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetState;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetStatus;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectTargetRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Use case that tells whether the articles redirects of a site lead to can be reached, so that a
 * list of rules can mark the ones leading to an offline or deleted article.
 */
public class GetRedirectTargetStates {

  /** The most articles one call may ask for, as many as one page of rules may hold. */
  public static final int MAX_ARTICLES = RedirectRuleFilter.MAX_LIMIT;

  private final AccessControl accessControl;
  private final RedirectTargetRepository targetRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param targetRepository tells whether the articles can be reached
   */
  @Inject
  public GetRedirectTargetStates(
      AccessControl accessControl, RedirectTargetRepository targetRepository) {
    this.accessControl = accessControl;
    this.targetRepository = targetRepository;
  }

  /**
   * Returns whether articles can be reached as targets of the redirects of a site.
   *
   * @param siteId the object identifier of the site or microsite
   * @param articleIds the object identifiers of the articles
   * @return one state per article, in the order asked for, each article once; an article the
   *     repository does not know is {@link RedirectTargetStatus#MISSING}
   * @throws AccessDeniedException if the user may not manage the redirects of the site
   * @throws InvalidRedirectRuleException if more than {@link #MAX_ARTICLES} articles are asked for
   */
  public List<RedirectTargetState> get(String siteId, Collection<String> articleIds) {
    if (!this.accessControl.isAllowManageRedirects(siteId)) {
      throw new AccessDeniedException("Not allowed to manage the redirects of the site");
    }
    Set<String> ids = new LinkedHashSet<>(articleIds);
    if (ids.size() > MAX_ARTICLES) {
      throw new InvalidRedirectRuleException(
          "At most " + MAX_ARTICLES + " articles can be checked at once");
    }
    if (ids.isEmpty()) {
      return List.of();
    }
    Map<String, RedirectTargetStatus> status = this.targetRepository.findStatus(siteId, ids);
    return ids.stream()
        .map(
            id ->
                new RedirectTargetState(id, status.getOrDefault(id, RedirectTargetStatus.MISSING)))
        .toList();
  }
}
