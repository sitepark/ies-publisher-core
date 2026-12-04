package com.sitepark.ies.publisher.core.redirect.port;

import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectConfig;

/** Provides the settings of the redirects of the installation. */
@SuppressWarnings("PMD.ImplicitFunctionalInterface") // a port, not a lambda target
public interface RedirectConfigStore {

  /**
   * Returns the settings of the installation.
   *
   * @return the stored settings, or {@link RedirectConfig#DEFAULT} if none are stored
   */
  RedirectConfig get();
}
