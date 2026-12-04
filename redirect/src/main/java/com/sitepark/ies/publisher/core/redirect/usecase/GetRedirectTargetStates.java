package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectRuleFilter;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetState;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetStatus;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectTargetRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Use case that tells whether the articles redirects of a site lead to can be reached, so that a
 * list of rules can mark the ones leading to an offline or deleted article.
 *
 * <p>The rules of a site are published in the channels its carrier articles are published in. A
 * target is online if it is published in all of them; while no carrier is published, if it is
 * published in any channel.
 */
public class GetRedirectTargetStates {

  /** The most articles one call may ask for, as many as one page of rules may hold. */
  public static final int MAX_ARTICLES = RedirectRuleFilter.MAX_LIMIT;

  private final AccessControl accessControl;
  private final SiteRepository siteRepository;
  private final RedirectTargetRepository targetRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param siteRepository provides the carrier articles of the site
   * @param targetRepository tells where the articles are published
   */
  @Inject
  public GetRedirectTargetStates(
      AccessControl accessControl,
      SiteRepository siteRepository,
      RedirectTargetRepository targetRepository) {
    this.accessControl = accessControl;
    this.siteRepository = siteRepository;
    this.targetRepository = targetRepository;
  }

  /**
   * Returns whether articles can be reached as targets of the redirects of a site.
   *
   * @param siteId the object identifier of the site or microsite
   * @param articleIds the object identifiers of the articles
   * @return one state per article, in the order asked for, each article once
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
    Set<String> ruleChannels = new HashSet<>();
    List<String> carriers = this.siteRepository.findCarriers(siteId);
    if (!carriers.isEmpty()) {
      this.targetRepository.findPublishedChannels(carriers).values().forEach(ruleChannels::addAll);
    }
    Map<String, Set<String>> published = this.targetRepository.findPublishedChannels(ids);
    return ids.stream()
        .map(id -> new RedirectTargetState(id, status(published.get(id), ruleChannels)))
        .toList();
  }

  private static RedirectTargetStatus status(
      @Nullable Set<String> channels, Set<String> ruleChannels) {
    if (channels == null) {
      return RedirectTargetStatus.MISSING;
    }
    boolean online =
        ruleChannels.isEmpty() ? !channels.isEmpty() : channels.containsAll(ruleChannels);
    return online ? RedirectTargetStatus.ONLINE : RedirectTargetStatus.OFFLINE;
  }
}
