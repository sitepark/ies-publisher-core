package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.ArticleAccess;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;

/**
 * Who may manage the redirects of an article: whoever may manage the redirects of the site, or
 * whoever may change the article while nobody else has locked it.
 */
final class ArticleRuleRights {

  private final AccessControl accessControl;
  private final ArticleAccess articleAccess;

  ArticleRuleRights(AccessControl accessControl, ArticleAccess articleAccess) {
    this.accessControl = accessControl;
    this.articleAccess = articleAccess;
  }

  boolean mayWrite(String articleId, String siteId) {
    return this.accessControl.isAllowManageRedirects(siteId)
        || (this.articleAccess.isAllowWriteArticle(articleId)
            && !this.articleAccess.isLockedByOther(articleId));
  }

  void checkWrite(String articleId, String siteId) {
    if (this.accessControl.isAllowManageRedirects(siteId)) {
      return;
    }
    if (!this.articleAccess.isAllowWriteArticle(articleId)) {
      throw new AccessDeniedException("Not allowed to change the article");
    }
    if (this.articleAccess.isLockedByOther(articleId)) {
      throw new AccessDeniedException("The article is locked by another user");
    }
  }
}
