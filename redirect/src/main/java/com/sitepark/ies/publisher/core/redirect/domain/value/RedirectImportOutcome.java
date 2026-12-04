package com.sitepark.ies.publisher.core.redirect.domain.value;

/** What an import does, or would do, with one row of the file. */
public enum RedirectImportOutcome {
  /** A new rule is created. */
  CREATE,
  /** Skipped: the site already has a rule with this source, active or deactivated. */
  EXISTS,
  /** Skipped: an earlier row of the file has the same source. */
  DUPLICATE,
  /** Skipped: the row is not a valid rule or the user may not create it. */
  INVALID;

  /**
   * Returns whether the row is imported.
   *
   * @return {@code true} for {@link #CREATE}
   */
  public boolean isImported() {
    return this == CREATE;
  }
}
