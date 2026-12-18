package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.EntryAccess;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;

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

  void checkWrite(String entryId, String siteId) {
    if (this.accessControl.isAllowManageRedirects(siteId)) {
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
