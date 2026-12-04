package com.sitepark.ies.publisher.core.redirect.port;

import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetStatus;
import java.util.Collection;
import java.util.Map;

/** Tells whether the articles redirects lead to can be reached. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface") // a port, not a lambda target
public interface RedirectTargetRepository {

  /**
   * Returns whether articles can be reached as targets of the redirects of a site: an article is
   * online if it is published where the rules of the site are published.
   *
   * @param siteId the object identifier of the site or microsite
   * @param articleIds the object identifiers of the articles, each once
   * @return the status of every article asked for
   */
  Map<String, RedirectTargetStatus> findStatus(String siteId, Collection<String> articleIds);
}
