package com.sitepark.ies.publisher.core.redirect.domain.value;

/** Whether the entry a redirect leads to can be reached on the site. */
public enum RedirectTargetStatus {

  /** The entry is published in every channel the rules of the site are published in. */
  ONLINE,

  /** The entry exists, but is not published in every channel the rules of the site are in. */
  OFFLINE,

  /** The entry does not exist (any more). */
  MISSING
}
