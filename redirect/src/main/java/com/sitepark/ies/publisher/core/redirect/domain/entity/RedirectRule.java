package com.sitepark.ies.publisher.core.redirect.domain.entity;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * A redirect rule: requests for a source path of a site are answered with a redirect to a target
 * article or URL.
 *
 * @param id the identifier assigned by the repository; {@code null} if not persisted yet
 * @param groupId the identifier of the group the rule belongs to, or {@code null}
 * @param siteId the object identifier of the site or microsite the rule belongs to
 * @param source the source path as entered
 * @param normalizedSource the source as compared with request paths; always derived from {@code
 *     source}, see {@link #normalizeSource(String)}
 * @param matchType whether the source must equal or only start the request path
 * @param target the article or URL to redirect to
 * @param status how requests are answered
 * @param validFrom the start of the validity, or {@code null} if valid from the beginning
 * @param validUntil the end of the validity (exclusive), or {@code null} if unlimited
 * @param active whether the rule is in use; an overwritten rule is deactivated, not deleted
 * @param deactivatedSince when the rule was deactivated, or {@code null} while active
 * @param version the version for optimistic locking, incremented by every update
 * @param createdAt when the rule was created, or {@code null} if not persisted yet
 * @param modifiedAt when the rule was last changed, or {@code null} if not persisted yet
 */
@SuppressWarnings("PMD.UnusedAssignment")
public record RedirectRule(
    @Nullable String id,
    @Nullable String groupId,
    String siteId,
    String source,
    String normalizedSource,
    RedirectMatchType matchType,
    RedirectTarget target,
    RedirectStatus status,
    @Nullable Instant validFrom,
    @Nullable Instant validUntil,
    boolean active,
    @Nullable Instant deactivatedSince,
    int version,
    @Nullable Instant createdAt,
    @Nullable Instant modifiedAt) {

  /** The longest source the storage can hold. */
  public static final int MAX_SOURCE_LENGTH = 500;

  /**
   * Validates the rule and derives the normalized source.
   *
   * @throws InvalidRedirectRuleException if a required value is missing, the source is too long,
   *     the validity is inverted, a time limit is set for a status other than 302 and 307, or an
   *     alias points to a URL instead of an article
   */
  public RedirectRule {
    require(siteId, "Site ID");
    require(source, "Source");
    normalizedSource = normalizeSource(source);
    if (source.length() > MAX_SOURCE_LENGTH || normalizedSource.length() > MAX_SOURCE_LENGTH) {
      throw new InvalidRedirectRuleException(
          "The source must not be longer than " + MAX_SOURCE_LENGTH + " characters");
    }
    Objects.requireNonNull(matchType, "Match type must not be null");
    Objects.requireNonNull(target, "Target must not be null");
    Objects.requireNonNull(status, "Status must not be null");
    if (validFrom != null && validUntil != null && !validFrom.isBefore(validUntil)) {
      throw new InvalidRedirectRuleException("The validity must end after it starts");
    }
    if ((validFrom != null || validUntil != null) && !status.isTemporary()) {
      throw new InvalidRedirectRuleException("Only 302 and 307 redirects can be limited in time");
    }
    if (status == RedirectStatus.ALIAS && target.url() != null) {
      throw new InvalidRedirectRuleException("An alias must point to an article, not to a URL");
    }
  }

  private static void require(@Nullable String value, String name) {
    if (value == null || value.isBlank()) {
      throw new InvalidRedirectRuleException(name + " must not be null or blank");
    }
  }

  /**
   * Normalizes a path the way the delivery does: lower case, a leading slash and no trailing
   * slash, except for the root.
   *
   * @param path the path to normalize
   * @return the normalized path
   */
  public static String normalizeSource(String path) {
    String lower = path.trim().toLowerCase(Locale.ROOT);
    int start = 0;
    int end = lower.length();
    while (start < end && lower.charAt(start) == '/') {
      start++;
    }
    while (end > start && lower.charAt(end - 1) == '/') {
      end--;
    }
    return "/" + lower.substring(start, end);
  }

  /**
   * Returns whether the validity of this rule intersects the validity of another one. A missing
   * start or end is open.
   *
   * @param other the rule to compare with
   * @return {@code true} if there is a point in time at which both are valid
   */
  public boolean overlaps(RedirectRule other) {
    boolean startsBeforeOtherEnds =
        this.validFrom == null
            || other.validUntil == null
            || this.validFrom.isBefore(other.validUntil);
    boolean otherStartsBeforeEnd =
        other.validFrom == null
            || this.validUntil == null
            || other.validFrom.isBefore(this.validUntil);
    return startsBeforeOtherEnds && otherStartsBeforeEnd;
  }

  /**
   * Returns whether the rule is active and its own validity contains the given time.
   *
   * @param at the time to check
   * @return {@code true} if the rule is active and valid at that time
   */
  public boolean isValidAt(Instant at) {
    return this.active
        && (this.validFrom == null || !at.isBefore(this.validFrom))
        && (this.validUntil == null || at.isBefore(this.validUntil));
  }

  /**
   * Returns a copy of this rule that is no longer in use.
   *
   * @param since the time of the deactivation
   * @return the deactivated rule
   */
  public RedirectRule deactivate(Instant since) {
    return this.toBuilder().active(false).deactivatedSince(since).build();
  }

  /**
   * Creates a new builder.
   *
   * @return a new, empty builder
   */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * Creates a builder pre-populated with the values of this rule.
   *
   * @return a builder initialized from this instance
   */
  public Builder toBuilder() {
    return new Builder(this);
  }

  /** Builder for {@link RedirectRule}. */
  @SuppressWarnings({"NullAway.Init", "PMD.TooManyMethods"})
  public static class Builder {
    private @Nullable String id;
    private @Nullable String groupId;
    private String siteId;
    private String source;
    private RedirectMatchType matchType = RedirectMatchType.EXACT;
    private RedirectTarget target;
    private RedirectStatus status = RedirectStatus.MOVED_PERMANENTLY;
    private @Nullable Instant validFrom;
    private @Nullable Instant validUntil;
    private boolean active = true;
    private @Nullable Instant deactivatedSince;
    private int version;
    private @Nullable Instant createdAt;
    private @Nullable Instant modifiedAt;

    /** Creates a new, empty builder. */
    protected Builder() {}

    private Builder(RedirectRule rule) {
      this.id = rule.id;
      this.groupId = rule.groupId;
      this.siteId = rule.siteId;
      this.source = rule.source;
      this.matchType = rule.matchType;
      this.target = rule.target;
      this.status = rule.status;
      this.validFrom = rule.validFrom;
      this.validUntil = rule.validUntil;
      this.active = rule.active;
      this.deactivatedSince = rule.deactivatedSince;
      this.version = rule.version;
      this.createdAt = rule.createdAt;
      this.modifiedAt = rule.modifiedAt;
    }

    /**
     * Sets the identifier.
     *
     * @param id the identifier, or {@code null} if not persisted yet
     * @return this builder
     */
    public Builder id(@Nullable String id) {
      this.id = id;
      return this;
    }

    /**
     * Sets the group.
     *
     * @param groupId the identifier of the group, or {@code null}
     * @return this builder
     */
    public Builder groupId(@Nullable String groupId) {
      this.groupId = groupId;
      return this;
    }

    /**
     * Sets the site.
     *
     * @param siteId the object identifier of the site or microsite
     * @return this builder
     */
    public Builder siteId(String siteId) {
      this.siteId = siteId;
      return this;
    }

    /**
     * Sets the source path.
     *
     * @param source the source path as entered
     * @return this builder
     */
    public Builder source(String source) {
      this.source = source;
      return this;
    }

    /**
     * Sets the match type; default is {@link RedirectMatchType#EXACT}.
     *
     * @param matchType the match type
     * @return this builder
     */
    public Builder matchType(RedirectMatchType matchType) {
      this.matchType = matchType;
      return this;
    }

    /**
     * Sets the target.
     *
     * @param target the article or URL to redirect to
     * @return this builder
     */
    public Builder target(RedirectTarget target) {
      this.target = target;
      return this;
    }

    /**
     * Sets the status; default is {@link RedirectStatus#MOVED_PERMANENTLY}.
     *
     * @param status how requests are answered
     * @return this builder
     */
    public Builder status(RedirectStatus status) {
      this.status = status;
      return this;
    }

    /**
     * Sets the start of the validity.
     *
     * @param validFrom the start, or {@code null} for valid from the beginning
     * @return this builder
     */
    public Builder validFrom(@Nullable Instant validFrom) {
      this.validFrom = validFrom;
      return this;
    }

    /**
     * Sets the end of the validity.
     *
     * @param validUntil the end (exclusive), or {@code null} for unlimited
     * @return this builder
     */
    public Builder validUntil(@Nullable Instant validUntil) {
      this.validUntil = validUntil;
      return this;
    }

    /**
     * Sets whether the rule is in use; default is {@code true}.
     *
     * @param active {@code true} if the rule is in use
     * @return this builder
     */
    public Builder active(boolean active) {
      this.active = active;
      return this;
    }

    /**
     * Sets when the rule was deactivated.
     *
     * @param deactivatedSince the time of the deactivation, or {@code null}
     * @return this builder
     */
    public Builder deactivatedSince(@Nullable Instant deactivatedSince) {
      this.deactivatedSince = deactivatedSince;
      return this;
    }

    /**
     * Sets the version for optimistic locking.
     *
     * @param version the version
     * @return this builder
     */
    public Builder version(int version) {
      this.version = version;
      return this;
    }

    /**
     * Sets the creation time.
     *
     * @param createdAt when the rule was created
     * @return this builder
     */
    public Builder createdAt(@Nullable Instant createdAt) {
      this.createdAt = createdAt;
      return this;
    }

    /**
     * Sets the time of the last change.
     *
     * @param modifiedAt when the rule was last changed
     * @return this builder
     */
    public Builder modifiedAt(@Nullable Instant modifiedAt) {
      this.modifiedAt = modifiedAt;
      return this;
    }

    /**
     * Builds the rule.
     *
     * @return the validated rule
     */
    public RedirectRule build() {
      return new RedirectRule(
          id,
          groupId,
          siteId,
          source,
          "",
          matchType,
          target,
          status,
          validFrom,
          validUntil,
          active,
          deactivatedSince,
          version,
          createdAt,
          modifiedAt);
    }
  }
}
