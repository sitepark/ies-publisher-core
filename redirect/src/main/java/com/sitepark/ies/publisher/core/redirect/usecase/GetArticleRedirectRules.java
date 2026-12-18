package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.value.ArticleRedirectRules;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.ArticleAccess;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that reads the redirect rules pointing to an article, for the editors of the article. */
public class GetArticleRedirectRules {

  private final ArticleAccess articleAccess;
  private final SiteRepository siteRepository;
  private final RedirectRuleRepository ruleRepository;
  private final ArticleRuleRights rights;

  /**
   * Creates the use case.
   *
   * @param accessControl tells who may manage the redirects of a site
   * @param articleAccess checks the rights of the current user on the article
   * @param siteRepository finds the site of the article
   * @param ruleRepository provides the rules
   */
  @Inject
  public GetArticleRedirectRules(
      AccessControl accessControl,
      ArticleAccess articleAccess,
      SiteRepository siteRepository,
      RedirectRuleRepository ruleRepository) {
    this.articleAccess = articleAccess;
    this.siteRepository = siteRepository;
    this.ruleRepository = ruleRepository;
    this.rights = new ArticleRuleRights(accessControl, articleAccess);
  }

  /**
   * Returns the rules that point to an article, the site new rules would belong to and whether the
   * current user may change them.
   *
   * @param articleId the object identifier of the article
   * @return the rules of the article
   * @throws AccessDeniedException if the user may not see the article
   */
  public ArticleRedirectRules get(String articleId) {
    if (!this.articleAccess.isAllowReadArticle(articleId)) {
      throw new AccessDeniedException("Not allowed to read the article");
    }
    String siteId = this.siteRepository.findSiteOf(articleId).orElse(null);
    boolean writable = siteId != null && this.rights.mayWrite(articleId, siteId);
    return new ArticleRedirectRules(
        siteId, writable, this.ruleRepository.findByTargetArticle(articleId));
  }
}
