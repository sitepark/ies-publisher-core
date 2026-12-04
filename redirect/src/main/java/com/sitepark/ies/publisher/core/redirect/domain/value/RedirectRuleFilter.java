package com.sitepark.ies.publisher.core.redirect.domain.value;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/**
 * Restricts and pages the rules of a site. All criteria are optional and combined with AND.
 *
 * @param text a text that must be contained in the source or in the target URL, ignoring case, or
 *     {@code null}
 * @param groupId only rules of this group, or {@code null}
 * @param ungrouped only rules without a group; takes precedence over {@code groupId}
 * @param status only rules with this status, or {@code null}
 * @param matchType only rules with this match type, or {@code null}
 * @param active only active (true) or only deactivated (false) rules, or {@code null} for both
 * @param offset the number of matching rules to skip
 * @param limit the maximum number of rules to return; 0 returns none but still counts
 */
public record RedirectRuleFilter(
    @Nullable String text,
    @Nullable String groupId,
    boolean ungrouped,
    @Nullable RedirectStatus status,
    @Nullable RedirectMatchType matchType,
    @Nullable Boolean active,
    int offset,
    int limit) {

  /** The page size used when none is given. */
  public static final int DEFAULT_LIMIT = 50;

  /** The largest page size. */
  public static final int MAX_LIMIT = 1000;

  /**
   * Validates the paging.
   *
   * @throws IllegalArgumentException if the offset is negative or the limit is outside {@code
   *     0..MAX_LIMIT}
   */
  public RedirectRuleFilter {
    if (offset < 0) {
      throw new IllegalArgumentException("The offset must not be negative");
    }
    if (limit < 0 || limit > MAX_LIMIT) {
      throw new IllegalArgumentException("The limit must be between 0 and " + MAX_LIMIT);
    }
  }

  /**
   * Returns a filter that matches every rule and returns the first page.
   *
   * @return the unrestricted filter
   */
  public static RedirectRuleFilter all() {
    return new RedirectRuleFilter(null, null, false, null, null, null, 0, DEFAULT_LIMIT);
  }

  /**
   * Checks whether a rule meets all criteria of the filter; the paging is not considered.
   *
   * @param rule the rule to check
   * @return {@code true} if the rule matches
   */
  public boolean matches(RedirectRule rule) {
    return this.groupMatches(rule) && this.attributesMatch(rule) && this.textMatches(rule);
  }

  private boolean groupMatches(RedirectRule rule) {
    if (this.ungrouped) {
      return rule.groupId() == null;
    }
    return this.groupId == null || this.groupId.equals(rule.groupId());
  }

  private boolean attributesMatch(RedirectRule rule) {
    return (this.status == null || rule.status() == this.status)
        && (this.matchType == null || rule.matchType() == this.matchType)
        && (this.active == null || rule.active() == this.active);
  }

  private boolean textMatches(RedirectRule rule) {
    if (this.text == null || this.text.isBlank()) {
      return true;
    }
    String needle = this.text.trim().toLowerCase(Locale.ROOT);
    String url = rule.target().url();
    return rule.normalizedSource().contains(needle)
        || (url != null && url.toLowerCase(Locale.ROOT).contains(needle));
  }
}
