package com.sitepark.ies.publisher.core.linkchecker.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.sitepark.ies.publisher.core.linkchecker.domain.exception.InvalidLinkCheckerConfigException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Configuration controlling whether and how the link checker runs. When it runs by itself is the
 * schedule of its task in the scheduling of the IES.
 */
// configurations stored before 2.0.0 still contain their own schedule
@JsonIgnoreProperties("scheduling")
public final class LinkCheckerConfig {

  private final boolean enabled;

  private final int parallel;

  private final int timeout;

  private final List<LinkCheckerExcludePattern> excludes;

  /** Minimum allowed number of links checked in parallel. */
  public static final int MIN_PARALLEL = 1;

  /** Maximum allowed number of links checked in parallel. */
  public static final int MAX_PARALLEL = 5;

  private LinkCheckerConfig(Builder builder) {
    this.enabled = builder.enabled;
    this.parallel = builder.parallel;
    this.timeout = builder.timeout;
    this.excludes = List.copyOf(builder.excludes);
  }

  /**
   * Returns whether the link checker is enabled.
   *
   * @return {@code true} if the link checker is enabled
   */
  public boolean isEnabled() {
    return this.enabled;
  }

  /**
   * Returns the number of links checked in parallel.
   *
   * @return the parallelism level
   */
  public int getParallel() {
    return this.parallel;
  }

  /**
   * Returns the request timeout in milliseconds used when checking a link.
   *
   * @return the timeout in milliseconds
   */
  public int getTimeout() {
    return this.timeout;
  }

  /**
   * Returns the patterns excluding matching URLs from being checked.
   *
   * @return the exclude patterns
   */
  public List<LinkCheckerExcludePattern> getExcludes() {
    return this.excludes;
  }

  /**
   * Creates a new builder for {@link LinkCheckerConfig}.
   *
   * @return a new builder
   */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * Creates a builder pre-populated with this instance's values.
   *
   * @return a builder initialized from this instance
   */
  public Builder toBuilder() {
    return new Builder(this);
  }

  @Override
  public int hashCode() {
    return Objects.hash(this.enabled, this.timeout, this.parallel, this.excludes);
  }

  @Override
  public boolean equals(Object o) {

    if (!(o instanceof LinkCheckerConfig that)) {
      return false;
    }

    return this.enabled == that.enabled
        && this.timeout == that.timeout
        && this.parallel == that.parallel
        && Objects.equals(this.excludes, that.excludes);
  }

  @Override
  public String toString() {
    return "LinkCheckerConfig [enabled="
        + enabled
        + ", parallel="
        + parallel
        + ", timeout="
        + timeout
        + ", excludes="
        + excludes
        + "]";
  }

  /** Builder for {@link LinkCheckerConfig}. */
  @SuppressWarnings("NullAway.Init")
  public static class Builder {

    private boolean enabled;

    private int parallel = MIN_PARALLEL;

    private int timeout;

    private final List<LinkCheckerExcludePattern> excludes = new ArrayList<>();

    /** Creates an empty builder. */
    protected Builder() {}

    /**
     * Creates a builder pre-populated with the given instance's values.
     *
     * @param instance the configuration to copy values from
     */
    protected Builder(LinkCheckerConfig instance) {
      this.enabled = instance.enabled;
      this.parallel = instance.parallel;
      this.timeout = instance.timeout;
      this.excludes.addAll(instance.excludes);
    }

    /**
     * Sets whether the link checker is enabled.
     *
     * @param enabled {@code true} to enable the link checker
     * @return this builder for chaining
     */
    public Builder enabled(boolean enabled) {
      this.enabled = enabled;
      return this;
    }

    /**
     * Sets the parallelism level.
     *
     * @param parallel the number of links to check in parallel; must be between {@link
     *     #MIN_PARALLEL} and {@link #MAX_PARALLEL}
     * @return this builder for chaining
     * @throws InvalidLinkCheckerConfigException if {@code parallel} is out of range
     */
    public Builder parallel(int parallel) {
      if (parallel < MIN_PARALLEL) {
        throw new InvalidLinkCheckerConfigException("Parallel must be greater than 0");
      }
      if (parallel > MAX_PARALLEL) {
        throw new InvalidLinkCheckerConfigException("Parallel must not be greater than 5");
      }
      this.parallel = parallel;
      return this;
    }

    /**
     * Sets the request timeout.
     *
     * @param timeout the request timeout in milliseconds
     * @return this builder for chaining
     */
    public Builder timeout(int timeout) {
      if (timeout < 0) {
        throw new InvalidLinkCheckerConfigException("Timeout must not be negative");
      }
      this.timeout = timeout;
      return this;
    }

    /**
     * Adds the given exclude patterns.
     *
     * @param excludes the patterns excluding matching URLs from being checked
     * @return this builder for chaining
     */
    public Builder excludes(List<LinkCheckerExcludePattern> excludes) {
      Objects.requireNonNull(excludes);
      for (LinkCheckerExcludePattern exclude : excludes) {
        this.exclude(exclude);
      }
      return this;
    }

    /**
     * Adds a single exclude pattern.
     *
     * @param exclude the pattern excluding matching URLs from being checked
     * @return this builder for chaining
     */
    public Builder exclude(LinkCheckerExcludePattern exclude) {
      Objects.requireNonNull(exclude);
      this.excludes.add(exclude);
      return this;
    }

    /**
     * Builds a new {@link LinkCheckerConfig} instance from this builder.
     *
     * @return the built instance
     */
    public LinkCheckerConfig build() {
      return new LinkCheckerConfig(this);
    }
  }
}
