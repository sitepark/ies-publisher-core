package com.sitepark.ies.publisher.core.redirect.domain.exception;

import com.sitepark.ies.sharedkernel.domain.DomainException;
import java.io.Serial;

/** Thrown when a redirect rule was changed by someone else since it was loaded (optimistic locking). */
public class RedirectRuleConflictException extends DomainException {
  @Serial private static final long serialVersionUID = 1L;

  /**
   * Creates a new exception with the given detail message.
   *
   * @param message the detail message
   */
  public RedirectRuleConflictException(String message) {
    super(message);
  }
}
