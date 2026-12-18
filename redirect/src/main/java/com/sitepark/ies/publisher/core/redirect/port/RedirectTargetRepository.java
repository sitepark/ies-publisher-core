package com.sitepark.ies.publisher.core.redirect.port;

import java.util.Collection;
import java.util.Map;
import java.util.Set;

/** Tells where the entries redirects lead to are published. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface") // a port, not a lambda target
public interface RedirectTargetRepository {

  /**
   * Returns the channels entries are published in.
   *
   * @param entryIds the object identifiers of the entries, each once
   * @return for every entry that exists the identifiers of the channels it is published in,
   *     empty if it is published nowhere; an entry that does not exist has no entry
   */
  Map<String, Set<String>> findPublishedChannels(Collection<String> entryIds);
}
