package com.sitepark.ies.publisher.core.redirect.port;

/**
 * The rights of the current user on an article, for the redirects that point to it. Editors manage
 * the redirects of an article with the right to change the article, without the right to manage
 * the redirects of the whole site.
 */
public interface ArticleAccess {

  /**
   * Returns whether the current user may see an article.
   *
   * @param articleId the object identifier of the article
   * @return {@code true} if the user may read the article
   */
  boolean isAllowReadArticle(String articleId);

  /**
   * Returns whether the current user may change an article.
   *
   * @param articleId the object identifier of the article
   * @return {@code true} if the user may change the article
   */
  boolean isAllowWriteArticle(String articleId);

  /**
   * Returns whether another user has locked an article for editing.
   *
   * @param articleId the object identifier of the article
   * @return {@code true} if the article is locked by someone other than the current user
   */
  boolean isLockedByOther(String articleId);
}
