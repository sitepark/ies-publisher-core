package com.sitepark.ies.publisher.core.redirect.port;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectGroup;
import java.util.List;
import java.util.Optional;

/** Persistence of redirect groups. */
public interface RedirectGroupRepository {

  /**
   * Returns a group.
   *
   * @param id the identifier of the group
   * @return the group, or empty if it does not exist
   */
  Optional<RedirectGroup> get(String id);

  /**
   * Returns the groups of a site.
   *
   * @param siteId the object identifier of the site or microsite
   * @return the groups, ordered by identifier
   */
  List<RedirectGroup> findBySite(String siteId);

  /**
   * Stores a new group.
   *
   * @param group the group; its identifier is ignored
   * @return the identifier assigned to the group
   */
  String create(RedirectGroup group);

  /**
   * Updates a group.
   *
   * @param group the group with the identifier of the stored one
   */
  void update(RedirectGroup group);

  /**
   * Deletes a group.
   *
   * @param id the identifier of the group
   */
  void remove(String id);
}
