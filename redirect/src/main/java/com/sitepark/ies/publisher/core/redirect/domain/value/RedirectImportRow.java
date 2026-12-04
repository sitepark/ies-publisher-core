package com.sitepark.ies.publisher.core.redirect.domain.value;

import org.jspecify.annotations.Nullable;

/**
 * The result of one row of an import file.
 *
 * @param line the line of the file the row starts in, the header being line 1
 * @param source the source of the row as written, empty if the row has none
 * @param outcome what the import does with the row
 * @param message the reason for a failure, or {@code null}
 */
public record RedirectImportRow(
    int line, String source, RedirectImportOutcome outcome, @Nullable String message) {}
