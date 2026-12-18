package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.ArticleAccess;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import jakarta.inject.Inject;

/** Use case that deletes a redirect rule pointing to an article, for the editors of the article. */
public class DeleteArticleRedirectRule {

  private final RedirectRuleRepository ruleRepository;
  private final RedirectPublisher publisher;
  private final ArticleRuleRights rights;

  /**
   * Creates the use case.
   *
   * @param accessControl tells who may manage the redirects of a site
   * @param articleAccess checks the rights of the current user on the article
   * @param ruleRepository loads and deletes the rule
   * @param publisher publishes the rules of the site again
   */
  @Inject
  public DeleteArticleRedirectRule(
      AccessControl accessControl,
      ArticleAccess articleAccess,
      RedirectRuleRepository ruleRepository,
      RedirectPublisher publisher) {
    this.ruleRepository = ruleRepository;
    this.publisher = publisher;
    this.rights = new ArticleRuleRights(accessControl, articleAccess);
  }

  /**
   * Deletes a rule that points to an article.
   *
   * @param articleId the object identifier of the article the rule points to
   * @param id the identifier of the rule
   * @throws RedirectNotFoundException if the rule does not exist or points elsewhere
   * @throws AccessDeniedException if the user may not change the article or someone else locked it
   */
  public void delete(String articleId, String id) {
    RedirectRule rule =
        this.ruleRepository
            .get(id)
            .filter(found -> articleId.equals(found.target().articleId()))
            .orElseThrow(() -> new RedirectNotFoundException("Redirect rule " + id + " not found"));
    this.rights.checkWrite(articleId, rule.siteId());
    this.ruleRepository.remove(id);
    this.publisher.republish(rule.siteId());
  }
}
