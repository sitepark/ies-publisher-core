import org.jspecify.annotations.NullMarked;

/**
 * Core module for the redirect database: rules and groups that map request paths of a site to
 * articles or URLs.
 */
@NullMarked
module com.sitepark.ies.publisher.core.redirect {
  exports com.sitepark.ies.publisher.core.redirect.domain.entity;
  exports com.sitepark.ies.publisher.core.redirect.domain.exception;
  exports com.sitepark.ies.publisher.core.redirect.domain.value;
  exports com.sitepark.ies.publisher.core.redirect.port;
  exports com.sitepark.ies.publisher.core.redirect.usecase;

  requires jakarta.inject;
  requires static org.jspecify;
  requires com.sitepark.ies.sharedkernel;
}
