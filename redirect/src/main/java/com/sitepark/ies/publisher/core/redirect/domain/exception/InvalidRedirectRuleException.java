package com.sitepark.ies.publisher.core.redirect.domain.exception;

import com.sitepark.ies.sharedkernel.domain.DomainException;
import java.io.Serial;

/** Thrown when a redirect rule or group violates a domain rule. */
public class InvalidRedirectRuleException extends DomainException {
  @Serial private static final long serialVersionUID = 1L;

  /**
   * Creates a new exception with the given detail message.
   *
   * @param message the detail message
   */
  public InvalidRedirectRuleException(String message) {
    super(message);
  }
}
