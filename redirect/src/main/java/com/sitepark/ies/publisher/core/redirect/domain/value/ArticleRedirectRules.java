package com.sitepark.ies.publisher.core.redirect.domain.value;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The redirect rules that point to an article.
 *
 * @param siteId the site or microsite new rules for the article belong to, or {@code null} if the
 *     article lies in no site with a carrier article for redirects
 * @param writable whether the current user may create and delete the rules of the article
 * @param rules the rules with the article as target, active and deactivated ones, of all sites
 */
public record ArticleRedirectRules(
    @Nullable String siteId, boolean writable, List<RedirectRule> rules) {

  /** Copies the rules. */
  public ArticleRedirectRules {
    rules = List.copyOf(rules);
  }
}
