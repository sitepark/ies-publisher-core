package com.sitepark.ies.publisher.core.redirect.domain.value;

/** How a redirect rule answers a request. */
public enum RedirectStatus {
  /** The target is delivered under the source path without a redirect. */
  ALIAS(0),
  /** Permanent redirect (HTTP 301). */
  MOVED_PERMANENTLY(301),
  /** Temporary redirect (HTTP 302). */
  FOUND(302),
  /** Temporary redirect that keeps the request method (HTTP 307). */
  TEMPORARY_REDIRECT(307),
  /** Permanent redirect that keeps the request method (HTTP 308). */
  PERMANENT_REDIRECT(308);

  private final int code;

  RedirectStatus(int code) {
    this.code = code;
  }

  /**
   * Returns the HTTP status code.
   *
   * @return the code, or {@code 0} for an alias
   */
  public int httpCode() {
    return this.code;
  }

  /**
   * Returns whether rules with this status may be limited in time.
   *
   * @return {@code true} for 302 and 307
   */
  public boolean isTemporary() {
    return this == FOUND || this == TEMPORARY_REDIRECT;
  }
}
