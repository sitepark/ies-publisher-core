package com.sitepark.ies.publisher.core.redirect.domain.value;

/** How the source of a redirect rule is compared with the request path. */
public enum RedirectMatchType {
  /** The request path must equal the source. */
  EXACT,
  /** The request path must start with the source. */
  PREFIX
}
