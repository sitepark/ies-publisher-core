package com.sitepark.ies.publisher.core.redirect.domain.exception;

import com.sitepark.ies.sharedkernel.domain.DomainException;
import java.io.Serial;

/** Thrown when a redirect group still contains rules and therefore cannot be deleted. */
public class RedirectGroupNotEmptyException extends DomainException {
  @Serial private static final long serialVersionUID = 1L;

  /**
   * Creates a new exception with the given detail message.
   *
   * @param message the detail message
   */
  public RedirectGroupNotEmptyException(String message) {
    super(message);
  }
}
