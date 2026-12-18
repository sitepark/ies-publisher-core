package com.sitepark.ies.publisher.core.redirect.domain.value;

import org.jspecify.annotations.Nullable;

/**
 * Target of a redirect rule: either an article, whose URL is resolved when publishing, or a free
 * URL. Exactly one of both is set. An article target may carry a query string that is appended to
 * the URL of the article; the query string of the request is appended after it.
 *
 * @param articleId the identifier of the target article, or {@code null} for a free URL
 * @param url the free target URL, or {@code null} for an article
 * @param queryString the query string appended to the URL of the article, without the leading
 *     {@code ?}, or {@code null}; only for an article
 */
public record RedirectTarget(
    @Nullable String articleId, @Nullable String url, @Nullable String queryString) {

  /** The longest free URL the storage can hold. */
  public static final int MAX_URL_LENGTH = 2048;

  /** The longest query string the storage can hold. */
  public static final int MAX_QUERY_STRING_LENGTH = 1024;

  /**
   * Validates that exactly one of article and URL is set and not blank, and that a query string
   * belongs to an article.
   *
   * @throws IllegalArgumentException if both or none are set, the given one is blank, or the query
   *     string is blank, starts with {@code ?}, is too long or is given for a URL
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
    if (queryString != null) {
      checkQueryString(queryString, hasArticle);
    }
  }

  /**
   * Creates a target without a query string.
   *
   * @param articleId the identifier of the target article, or {@code null} for a free URL
   * @param url the free target URL, or {@code null} for an article
   */
  public RedirectTarget(@Nullable String articleId, @Nullable String url) {
    this(articleId, url, null);
  }

  private static void checkQueryString(String queryString, boolean hasArticle) {
    if (!hasArticle) {
      throw new IllegalArgumentException("Only an article target can have a query string");
    }
    if (queryString.isBlank()) {
      throw new IllegalArgumentException("Query string must not be blank");
    }
    if (queryString.startsWith("?")) {
      throw new IllegalArgumentException("Query string must not start with '?'");
    }
    if (queryString.length() > MAX_QUERY_STRING_LENGTH) {
      throw new IllegalArgumentException(
          "Query string must not be longer than " + MAX_QUERY_STRING_LENGTH + " characters");
    }
  }

  /**
   * Creates a target pointing to an article.
   *
   * @param articleId the identifier of the article
   * @return the target
   */
  public static RedirectTarget article(String articleId) {
    return new RedirectTarget(articleId, null, null);
  }

  /**
   * Creates a target pointing to an article with a query string. A leading {@code ?} is removed; an
   * empty or blank query string means none.
   *
   * @param articleId the identifier of the article
   * @param queryString the query string appended to the URL of the article, or {@code null}
   * @return the target
   */
  public static RedirectTarget article(String articleId, @Nullable String queryString) {
    String query = queryString == null ? "" : queryString.strip();
    if (query.startsWith("?")) {
      query = query.substring(1).strip();
    }
    return new RedirectTarget(articleId, null, query.isEmpty() ? null : query);
  }

  /**
   * Creates a target pointing to a free URL.
   *
   * @param url the URL
   * @return the target
   */
  public static RedirectTarget url(String url) {
    return new RedirectTarget(null, url, null);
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
