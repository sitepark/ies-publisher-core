package com.sitepark.ies.publisher.core.redirect.usecase;

import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The redirects of a site that are valid at a point in time.
 *
 * @param redirects the valid redirects, the oldest rule first
 * @param nextChange the next time a rule becomes valid or expires, or {@code null} if the redirects
 *     stay as they are
 */
public record PublishableRedirectRules(
    List<PublishableRedirect> redirects, @Nullable Instant nextChange) {

  /**
   * Copies the list.
   *
   * @param redirects the valid redirects
   * @param nextChange the next change of the validity, or {@code null}
   */
  public PublishableRedirectRules {
    redirects = List.copyOf(redirects);
  }
}
