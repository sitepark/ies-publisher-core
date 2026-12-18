package com.sitepark.ies.publisher.core.redirect.port;

/**
 * The rights of the current user on an entry, for the redirects that point to it. Editors manage
 * the redirects of an entry with the right to change the entry, without the right to manage
 * the redirects of the whole site.
 */
public interface EntryAccess {

  /**
   * Returns whether the current user may see an entry.
   *
   * @param entryId the object identifier of the entry
   * @return {@code true} if the user may read the entry
   */
  boolean isEntryReadable(String entryId);

  /**
   * Returns whether the current user may change an entry.
   *
   * @param entryId the object identifier of the entry
   * @return {@code true} if the user may change the entry
   */
  boolean isEntryWritable(String entryId);

  /**
   * Returns whether another user has locked an entry for editing.
   *
   * @param entryId the object identifier of the entry
   * @return {@code true} if the entry is locked by someone other than the current user
   */
  boolean isEntryLockedByOther(String entryId);
}
