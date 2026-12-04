package com.sitepark.ies.publisher.core.redirect.domain.value;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import java.util.List;

/**
 * One page of the rules matching a filter.
 *
 * @param rules the rules of the page, ordered by identifier
 * @param total the number of all rules matching the filter, independent of the paging
 */
public record RedirectRulePage(List<RedirectRule> rules, int total) {

  /** Copies the rules so that the page cannot be changed afterwards. */
  public RedirectRulePage {
    rules = List.copyOf(rules);
  }
}
