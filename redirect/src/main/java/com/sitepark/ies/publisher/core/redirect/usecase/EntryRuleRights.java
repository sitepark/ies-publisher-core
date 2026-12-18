package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.EntryAccess;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import org.jspecify.annotations.Nullable;

/**
 * Who may manage the redirects of an entry: whoever may manage the redirects of the site, or
 * whoever may change the entry while nobody else has locked it.
 */
final class EntryRuleRights {

  private final AccessControl accessControl;
  private final EntryAccess entryAccess;

  EntryRuleRights(AccessControl accessControl, EntryAccess entryAccess) {
    this.accessControl = accessControl;
    this.entryAccess = entryAccess;
  }

  boolean mayWrite(String entryId, String siteId) {
    return this.accessControl.isAllowManageRedirects(siteId)
        || (this.entryAccess.isEntryWritable(entryId)
            && !this.entryAccess.isEntryLockedByOther(entryId));
  }

  /**
   * Checks the rights before anything else, so that nobody learns from the answer whether the
   * entry lies in a site or a rule exists. Without a site only the rights on the entry count.
   *
   * @param entryId the entry
   * @param siteId the site of the entry or the rule, or {@code null} if there is none
   * @throws AccessDeniedException if the user may not change the entry or someone else locked it
   */
  void checkWrite(String entryId, @Nullable String siteId) {
    if (siteId != null && this.accessControl.isAllowManageRedirects(siteId)) {
      return;
    }
    if (!this.entryAccess.isEntryWritable(entryId)) {
      throw new AccessDeniedException("Not allowed to change the entry");
    }
    if (this.entryAccess.isEntryLockedByOther(entryId)) {
      throw new AccessDeniedException("The entry is locked by another user");
    }
  }
}
