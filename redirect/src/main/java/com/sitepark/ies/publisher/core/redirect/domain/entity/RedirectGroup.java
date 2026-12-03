package com.sitepark.ies.publisher.core.redirect.domain.entity;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * A group of redirect rules, e.g. of one campaign, with a common validity.
 *
 * @param id the identifier assigned by the repository; {@code null} if not persisted yet
 * @param siteId the object identifier of the site or microsite the group belongs to
 * @param name the name of the group
 * @param validFrom the start of the validity, or {@code null} if valid from the beginning
 * @param validUntil the end of the validity (exclusive), or {@code null} if unlimited; a rule can
 *     override it
 * @param createdAt when the group was created, or {@code null} if not persisted yet
 * @param modifiedAt when the group was last changed, or {@code null} if not persisted yet
 */
public record RedirectGroup(
    @Nullable String id,
    String siteId,
    String name,
    @Nullable Instant validFrom,
    @Nullable Instant validUntil,
    @Nullable Instant createdAt,
    @Nullable Instant modifiedAt) {

  /** The longest name the storage can hold. */
  public static final int MAX_NAME_LENGTH = 255;

  /**
   * Validates the group.
   *
   * @throws InvalidRedirectRuleException if site or name is blank or the validity is inverted
   */
  public RedirectGroup {
    if (siteId == null || siteId.isBlank()) {
      throw new InvalidRedirectRuleException("Site ID must not be null or blank");
    }
    if (name == null || name.isBlank()) {
      throw new InvalidRedirectRuleException("Name must not be null or blank");
    }
    if (name.length() > MAX_NAME_LENGTH) {
      throw new InvalidRedirectRuleException(
          "The name must not be longer than " + MAX_NAME_LENGTH + " characters");
    }
    if (validFrom != null && validUntil != null && !validFrom.isBefore(validUntil)) {
      throw new InvalidRedirectRuleException("The validity must end after it starts");
    }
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
   * Creates a builder pre-populated with the values of this group.
   *
   * @return a builder initialized from this instance
   */
  public Builder toBuilder() {
    return new Builder(this);
  }

  /** Builder for {@link RedirectGroup}. */
  @SuppressWarnings("NullAway.Init")
  public static class Builder {
    private @Nullable String id;
    private String siteId;
    private String name;
    private @Nullable Instant validFrom;
    private @Nullable Instant validUntil;
    private @Nullable Instant createdAt;
    private @Nullable Instant modifiedAt;

    /** Creates a new, empty builder. */
    protected Builder() {}

    private Builder(RedirectGroup group) {
      this.id = group.id;
      this.siteId = group.siteId;
      this.name = group.name;
      this.validFrom = group.validFrom;
      this.validUntil = group.validUntil;
      this.createdAt = group.createdAt;
      this.modifiedAt = group.modifiedAt;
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
     * Sets the name.
     *
     * @param name the name of the group
     * @return this builder
     */
    public Builder name(String name) {
      this.name = name;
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
     * Sets the creation time.
     *
     * @param createdAt when the group was created
     * @return this builder
     */
    public Builder createdAt(@Nullable Instant createdAt) {
      this.createdAt = createdAt;
      return this;
    }

    /**
     * Sets the time of the last change.
     *
     * @param modifiedAt when the group was last changed
     * @return this builder
     */
    public Builder modifiedAt(@Nullable Instant modifiedAt) {
      this.modifiedAt = modifiedAt;
      return this;
    }

    /**
     * Builds the group.
     *
     * @return the validated group
     */
    public RedirectGroup build() {
      return new RedirectGroup(id, siteId, name, validFrom, validUntil, createdAt, modifiedAt);
    }
  }
}
