package com.sitepark.ies.publisher.core.redirect.domain.value;

import java.util.Objects;

/**
 * Whether an entry can be reached as the target of the redirects of a site.
 *
 * @param entryId the object identifier of the entry
 * @param status whether it can be reached
 */
public record RedirectTargetState(String entryId, RedirectTargetStatus status) {

  /**
   * Validates the state.
   *
   * @throws NullPointerException if an argument is {@code null}
   */
  public RedirectTargetState {
    Objects.requireNonNull(entryId, "entryId must not be null");
    Objects.requireNonNull(status, "status must not be null");
  }
}
