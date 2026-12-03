package com.sitepark.ies.publisher.core.redirect.port;

/** Publishes the redirects of a site again after they have changed. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface")
public interface RedirectPublisher {

  /**
   * Publishes the rule file of a site again, so that it reflects the current rules. The publication
   * runs asynchronously; a site without a carrier article is left alone.
   *
   * @param siteId the object identifier of the site or microsite
   */
  void republish(String siteId);
}
