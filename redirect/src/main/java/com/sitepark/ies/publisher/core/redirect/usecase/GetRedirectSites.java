package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import jakarta.inject.Inject;
import java.util.List;

/** Use case that determines the sites whose redirects the current user may manage. */
public class GetRedirectSites {

  private final AccessControl accessControl;
  private final SiteRepository siteRepository;

  /**
   * Creates the use case.
   *
   * @param accessControl checks the rights of the current user
   * @param siteRepository provides the sites that can have redirects
   */
  @Inject
  public GetRedirectSites(AccessControl accessControl, SiteRepository siteRepository) {
    this.accessControl = accessControl;
    this.siteRepository = siteRepository;
  }

  /**
   * Returns the sites that can have redirects and whose redirects the user may manage.
   *
   * @return the object identifiers of the sites
   */
  public List<String> get() {
    return this.siteRepository.findAll().stream()
        .filter(this.accessControl::isAllowManageRedirects)
        .toList();
  }
}
