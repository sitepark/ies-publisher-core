package com.sitepark.ies.publisher.core.redirect.domain.value;

/** What an import does, or would do, with one row of the file. */
public enum RedirectImportOutcome {
  /** A new rule is created. */
  CREATE,
  /** A new rule is created and the colliding rules are deactivated. */
  OVERWRITE,
  /** The rule collides with an active rule and overwriting was not requested. */
  COLLISION,
  /** The row is not a valid rule. */
  INVALID;

  /**
   * Returns whether the row prevents the import.
   *
   * @return {@code true} for {@link #COLLISION} and {@link #INVALID}
   */
  public boolean isFailure() {
    return this == COLLISION || this == INVALID;
  }
}
