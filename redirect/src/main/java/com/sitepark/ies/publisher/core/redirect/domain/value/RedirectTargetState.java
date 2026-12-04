package com.sitepark.ies.publisher.core.redirect.domain.value;

import java.util.Objects;

/**
 * Whether an article can be reached as the target of the redirects of a site.
 *
 * @param articleId the object identifier of the article
 * @param status whether it can be reached
 */
public record RedirectTargetState(String articleId, RedirectTargetStatus status) {

  /**
   * Validates the state.
   *
   * @throws NullPointerException if an argument is {@code null}
   */
  public RedirectTargetState {
    Objects.requireNonNull(articleId, "articleId must not be null");
    Objects.requireNonNull(status, "status must not be null");
  }
}
