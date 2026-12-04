package com.sitepark.ies.publisher.core.redirect.domain.value;

import java.time.Duration;

/**
 * The settings of the redirects of an installation.
 *
 * @param retentionDays how many days a deactivated rule is kept before the daily clean-up deletes
 *     it
 */
public record RedirectConfig(int retentionDays) {

  /** The days a deactivated rule is kept unless the installation says otherwise. */
  public static final int DEFAULT_RETENTION_DAYS = 90;

  /** The shortest retention in days. */
  public static final int MIN_RETENTION_DAYS = 1;

  /** The settings of an installation that changed none of them. */
  public static final RedirectConfig DEFAULT = new RedirectConfig(DEFAULT_RETENTION_DAYS);

  /**
   * Validates the settings.
   *
   * @throws IllegalArgumentException if the retention is shorter than one day
   */
  public RedirectConfig {
    if (retentionDays < MIN_RETENTION_DAYS) {
      throw new IllegalArgumentException("retentionDays must be at least 1: " + retentionDays);
    }
  }

  /**
   * Returns how long a deactivated rule is kept.
   *
   * @return the retention
   */
  public Duration retention() {
    return Duration.ofDays(this.retentionDays);
  }
}
