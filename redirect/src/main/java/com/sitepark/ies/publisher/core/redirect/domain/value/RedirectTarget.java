package com.sitepark.ies.publisher.core.redirect.domain.value;

import org.jspecify.annotations.Nullable;

/**
 * Target of a redirect rule: either an article, whose URL is resolved when publishing, or a free
 * URL. Exactly one of both is set.
 *
 * @param articleId the identifier of the target article, or {@code null} for a free URL
 * @param url the free target URL, or {@code null} for an article
 */
public record RedirectTarget(@Nullable String articleId, @Nullable String url) {

  /** The longest free URL the storage can hold. */
  public static final int MAX_URL_LENGTH = 2048;

  /**
   * Validates that exactly one of article and URL is set and not blank.
   *
   * @throws IllegalArgumentException if both or none are set, or the given one is blank
   */
  public RedirectTarget {
    boolean hasArticle = articleId != null;
    boolean hasUrl = url != null;
    if (hasArticle == hasUrl) {
      throw new IllegalArgumentException("Exactly one of article ID and URL must be set");
    }
    if (articleId != null && articleId.isBlank()) {
      throw new IllegalArgumentException("Article ID must not be blank");
    }
    if (url != null && url.isBlank()) {
      throw new IllegalArgumentException("URL must not be blank");
    }
    if (url != null && url.length() > MAX_URL_LENGTH) {
      throw new IllegalArgumentException(
          "URL must not be longer than " + MAX_URL_LENGTH + " characters");
    }
  }

  /**
   * Creates a target pointing to an article.
   *
   * @param articleId the identifier of the article
   * @return the target
   */
  public static RedirectTarget article(String articleId) {
    return new RedirectTarget(articleId, null);
  }

  /**
   * Creates a target pointing to a free URL.
   *
   * @param url the URL
   * @return the target
   */
  public static RedirectTarget url(String url) {
    return new RedirectTarget(null, url);
  }

  /**
   * Returns whether the target is an article.
   *
   * @return {@code true} if the target is an article, {@code false} for a free URL
   */
  public boolean isArticle() {
    return this.articleId != null;
  }
}
