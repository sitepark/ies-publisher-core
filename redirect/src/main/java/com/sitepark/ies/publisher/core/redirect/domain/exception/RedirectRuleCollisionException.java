package com.sitepark.ies.publisher.core.redirect.domain.exception;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.sharedkernel.domain.DomainException;
import java.io.Serial;
import java.util.List;

/**
 * Thrown when active rules of the same site already use the same source with an overlapping
 * validity.
 */
public class RedirectRuleCollisionException extends DomainException {
  @Serial private static final long serialVersionUID = 1L;

  private final transient List<RedirectRule> collisions;

  /**
   * Creates a new exception.
   *
   * @param collisions the existing rules that collide with the rule to store
   */
  public RedirectRuleCollisionException(List<RedirectRule> collisions) {
    super("The source is already used by " + collisions.size() + " active redirect rule(s)");
    this.collisions = List.copyOf(collisions);
  }

  /**
   * Returns the colliding rules.
   *
   * @return the existing rules
   */
  public List<RedirectRule> getCollisions() {
    return this.collisions;
  }
}
