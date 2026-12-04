package com.sitepark.ies.publisher.core.redirect.domain.value;

import java.util.List;

/**
 * The result of an import.
 *
 * @param applied whether the rules were written; {@code false} for a dry run and for a file with a
 *     failed row, in which case nothing is written
 * @param rows the result of each row, in the order of the file
 */
public record RedirectImportResult(boolean applied, List<RedirectImportRow> rows) {

  /** Copies the rows so that the result cannot be changed afterwards. */
  public RedirectImportResult {
    rows = List.copyOf(rows);
  }

  /**
   * Counts the rows with an outcome.
   *
   * @param outcome the outcome to count
   * @return the number of rows with that outcome
   */
  public int count(RedirectImportOutcome outcome) {
    return (int) this.rows.stream().filter(row -> row.outcome() == outcome).count();
  }

  /**
   * Returns whether a row prevents the import.
   *
   * @return {@code true} if a row collides or is invalid
   */
  public boolean hasFailures() {
    return this.rows.stream().anyMatch(row -> row.outcome().isFailure());
  }
}
