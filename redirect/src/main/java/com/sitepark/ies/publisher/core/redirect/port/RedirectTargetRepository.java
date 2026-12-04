package com.sitepark.ies.publisher.core.redirect.port;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/** Tells where the articles redirects lead to are published. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface") // a port, not a lambda target
public interface RedirectTargetRepository {

  /**
   * Returns the channels articles are published in.
   *
   * @param articleIds the object identifiers of the articles, each once
   * @return for every article that exists the identifiers of the channels it is published in,
   *     empty if it is published nowhere; an article that does not exist has no entry
   */
  Map<String, Set<String>> findPublishedChannels(Collection<String> articleIds);
}
