package com.sitepark.ies.publisher.core.redirect.domain.value;

/** Whether the article a redirect leads to can be reached on the site. */
public enum RedirectTargetStatus {

  /** The article is published where the rules of the site are published. */
  ONLINE,

  /** The article exists, but is not published where the rules of the site are published. */
  OFFLINE,

  /** The article does not exist (any more). */
  MISSING
}
