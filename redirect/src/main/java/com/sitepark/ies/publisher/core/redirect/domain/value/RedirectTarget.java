package com.sitepark.ies.publisher.core.redirect.domain.value;

import org.jspecify.annotations.Nullable;

/**
 * Target of a redirect rule: either an entry, whose URL is resolved when publishing, or a free
 * URL. Exactly one of both is set. An entry target may carry a query string that is appended to
 * the URL of the entry; the query string of the request is appended after it.
 *
 * @param entryId the identifier of the target entry, or {@code null} for a free URL
 * @param url the free target URL, or {@code null} for an entry
 * @param queryString the query string appended to the URL of the entry, without the leading
 *     {@code ?}, or {@code null}; only for an entry
 */
public record RedirectTarget(
    @Nullable String entryId, @Nullable String url, @Nullable String queryString) {

  /** The longest free URL the storage can hold. */
  public static final int MAX_URL_LENGTH = 2048;

  /** The longest query string the storage can hold. */
  public static final int MAX_QUERY_STRING_LENGTH = 1024;

  /**
   * Validates that exactly one of entry and URL is set and not blank, and that a query string
   * belongs to an entry.
   *
   * @throws IllegalArgumentException if both or none are set, the given one is blank, or the query
   *     string is blank, starts with {@code ?}, is too long or is given for a URL
   */
  public RedirectTarget {
    boolean hasEntry = entryId != null;
    boolean hasUrl = url != null;
    if (hasEntry == hasUrl) {
      throw new IllegalArgumentException("Exactly one of entry ID and URL must be set");
    }
    if (entryId != null && entryId.isBlank()) {
      throw new IllegalArgumentException("Entry ID must not be blank");
    }
    if (url != null && url.isBlank()) {
      throw new IllegalArgumentException("URL must not be blank");
    }
    if (url != null && url.length() > MAX_URL_LENGTH) {
      throw new IllegalArgumentException(
          "URL must not be longer than " + MAX_URL_LENGTH + " characters");
    }
    if (queryString != null) {
      checkQueryString(queryString, hasEntry);
    }
  }

  /**
   * Creates a target without a query string.
   *
   * @param entryId the identifier of the target entry, or {@code null} for a free URL
   * @param url the free target URL, or {@code null} for an entry
   */
  public RedirectTarget(@Nullable String entryId, @Nullable String url) {
    this(entryId, url, null);
  }

  private static void checkQueryString(String queryString, boolean hasEntry) {
    if (!hasEntry) {
      throw new IllegalArgumentException("Only an entry target can have a query string");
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
   * Creates a target pointing to an entry.
   *
   * @param entryId the identifier of the entry
   * @return the target
   */
  public static RedirectTarget entry(String entryId) {
    return new RedirectTarget(entryId, null, null);
  }

  /**
   * Creates a target pointing to an entry with a query string. A leading {@code ?} is removed; an
   * empty or blank query string means none.
   *
   * @param entryId the identifier of the entry
   * @param queryString the query string appended to the URL of the entry, or {@code null}
   * @return the target
   */
  public static RedirectTarget entry(String entryId, @Nullable String queryString) {
    String query = queryString == null ? "" : queryString.strip();
    if (query.startsWith("?")) {
      query = query.substring(1).strip();
    }
    return new RedirectTarget(entryId, null, query.isEmpty() ? null : query);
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
   * Returns whether the target is an entry.
   *
   * @return {@code true} if the target is an entry, {@code false} for a free URL
   */
  public boolean isEntry() {
    return this.entryId != null;
  }
}
