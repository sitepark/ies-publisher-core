package com.sitepark.ies.publisher.core.redirect.domain.value;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The redirect rules that point to an entry.
 *
 * @param siteId the site or microsite new rules for the entry belong to, or {@code null} if the
 *     entry lies in no site with a carrier entry for redirects
 * @param writable whether the current user may create and delete the rules of the entry
 * @param rules the rules with the entry as target, active and deactivated ones, of all sites
 */
public record EntryRedirectRules(
    @Nullable String siteId, boolean writable, List<RedirectRule> rules) {

  /** Copies the rules. */
  public EntryRedirectRules {
    rules = List.copyOf(rules);
  }
}
