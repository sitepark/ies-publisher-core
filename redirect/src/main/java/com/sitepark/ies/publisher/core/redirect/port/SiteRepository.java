package com.sitepark.ies.publisher.core.redirect.port;

import java.util.List;
import java.util.Optional;

/**
 * Provides the sites and microsites redirects can belong to. These are the ones that have a carrier
 * entry for the redirect rules; editors create the entry by hand.
 */
public interface SiteRepository {

  /**
   * Returns whether redirects can belong to a site or microsite.
   *
   * @param siteId the object identifier of the site or microsite
   * @return {@code true} if it exists and has a carrier entry
   */
  boolean exists(String siteId);

  /**
   * Returns the sites and microsites redirects can belong to.
   *
   * @return the object identifiers of the sites, each once
   */
  List<String> findAll();

  /**
   * Returns the carrier entries of a site or microsite: the rules of the site are published where
   * they are published.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the object identifiers of its carrier entries, empty if it has none
   */
  List<String> findCarriers(String siteId);

  /**
   * Returns the site or microsite the redirects of an entry belong to: the nearest one above the
   * entry that has a carrier entry.
   *
   * @param entryId the object identifier of the entry
   * @return the object identifier of the site, or empty if no site above the entry has one
   */
  Optional<String> findSiteOf(String entryId);
}
