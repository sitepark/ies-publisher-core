package com.sitepark.ies.publisher.core.redirect.port;

/** Provides the sites and microsites redirects can belong to. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface SiteRepository {

  /**
   * Returns whether a site or microsite exists.
   *
   * @param siteId the object identifier of the site or microsite
   * @return {@code true} if it exists
   */
  boolean exists(String siteId);
}
