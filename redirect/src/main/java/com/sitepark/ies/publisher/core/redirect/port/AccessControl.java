package com.sitepark.ies.publisher.core.redirect.port;

/** Authorization contract for the redirect operations of the current user. */
public interface AccessControl {

  /**
   * Returns whether the current user may manage the redirects of a site.
   *
   * @param siteId the object identifier of the site or microsite
   * @return {@code true} if creating, changing, deactivating and deleting is permitted
   */
  boolean isAllowManageRedirects(String siteId);

  /**
   * Returns whether the current user may create prefix rules.
   *
   * @return {@code true} for administrators
   */
  boolean isAllowPrefixRules();

  /**
   * Returns whether the current user may overwrite existing rules with the same source.
   *
   * @return {@code true} for editorial administrators
   */
  boolean isAllowOverwriteRedirects();
}
