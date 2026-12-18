package com.sitepark.ies.publisher.core.redirect.port;

import java.util.List;
import java.util.Optional;

/**
 * Provides the sites and microsites redirects can belong to. These are the ones that have a carrier
 * article for the redirect rules; editors create the article by hand.
 */
public interface SiteRepository {

  /**
   * Returns whether redirects can belong to a site or microsite.
   *
   * @param siteId the object identifier of the site or microsite
   * @return {@code true} if it exists and has a carrier article
   */
  boolean exists(String siteId);

  /**
   * Returns the sites and microsites redirects can belong to.
   *
   * @return the object identifiers of the sites, each once
   */
  List<String> findAll();

  /**
   * Returns the carrier articles of a site or microsite: the rules of the site are published where
   * they are published.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the object identifiers of its carrier articles, empty if it has none
   */
  List<String> findCarriers(String siteId);

  /**
   * Returns the site or microsite the redirects of an article belong to: the nearest one above the
   * article that has a carrier article.
   *
   * @param articleId the object identifier of the article
   * @return the object identifier of the site, or empty if no site above the article has one
   */
  Optional<String> findSiteOf(String articleId);
}
