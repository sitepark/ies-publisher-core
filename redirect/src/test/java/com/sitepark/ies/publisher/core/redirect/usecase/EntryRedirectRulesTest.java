package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectNotFoundException;
import com.sitepark.ies.publisher.core.redirect.domain.exception.RedirectRuleCollisionException;
import com.sitepark.ies.publisher.core.redirect.domain.value.EntryRedirectRules;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.EntryAccess;
import com.sitepark.ies.publisher.core.redirect.port.RedirectPublisher;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@SuppressWarnings("PMD.TooManyMethods")
class EntryRedirectRulesTest {

  private static final String ENTRY = "42";
  private static final String SITE = "1";

  private AccessControl accessControl;
  private EntryAccess entryAccess;
  private SiteRepository siteRepository;
  private RedirectRuleRepository ruleRepository;
  private RedirectPublisher publisher;

  @BeforeEach
  void setUp() {
    this.accessControl = mock();
    this.entryAccess = mock();
    this.siteRepository = mock();
    this.ruleRepository = mock();
    this.publisher = mock();
    when(this.entryAccess.isEntryReadable(ENTRY)).thenReturn(true);
    when(this.entryAccess.isEntryWritable(ENTRY)).thenReturn(true);
    when(this.siteRepository.findSiteOf(ENTRY)).thenReturn(Optional.of(SITE));
  }

  private GetEntryRedirectRules getUseCase() {
    return new GetEntryRedirectRules(
        this.accessControl, this.entryAccess, this.siteRepository, this.ruleRepository);
  }

  private StoreEntryRedirectRule storeUseCase() {
    return new StoreEntryRedirectRule(
        this.accessControl,
        this.entryAccess,
        this.siteRepository,
        this.ruleRepository,
        this.publisher);
  }

  private DeleteEntryRedirectRule deleteUseCase() {
    return new DeleteEntryRedirectRule(
        this.accessControl, this.entryAccess, this.ruleRepository, this.publisher);
  }

  private static RedirectRule rule(String id, String entryId) {
    return RedirectRule.builder()
        .id(id)
        .siteId(SITE)
        .source("/old")
        .target(RedirectTarget.entry(entryId))
        .build();
  }

  @Test
  void testGetReturnsTheRulesTheSiteAndTheRight() {
    when(this.ruleRepository.findByTargetEntry(ENTRY)).thenReturn(List.of(rule("7", ENTRY)));

    assertThat(this.getUseCase().get(ENTRY))
        .as("rules of the entry")
        .isEqualTo(new EntryRedirectRules(SITE, true, List.of(rule("7", ENTRY))));
  }

  @Test
  void testGetWithoutSiteIsReadOnly() {
    when(this.siteRepository.findSiteOf(ENTRY)).thenReturn(Optional.empty());

    assertThat(this.getUseCase().get(ENTRY))
        .as("no site")
        .isEqualTo(new EntryRedirectRules(null, false, List.of()));
  }

  @Test
  void testGetLockedByOtherIsReadOnly() {
    when(this.entryAccess.isEntryLockedByOther(ENTRY)).thenReturn(true);

    assertThat(this.getUseCase().get(ENTRY).writable()).as("locked").isFalse();
  }

  @Test
  void testGetWithTheRightOfTheSiteIsWritable() {
    when(this.entryAccess.isEntryWritable(ENTRY)).thenReturn(false);
    when(this.accessControl.isAllowManageRedirects(SITE)).thenReturn(true);

    assertThat(this.getUseCase().get(ENTRY).writable()).as("site right").isTrue();
  }

  @Test
  void testGetNeedsTheReadRight() {
    when(this.entryAccess.isEntryReadable(ENTRY)).thenReturn(false);

    assertThatThrownBy(() -> this.getUseCase().get(ENTRY))
        .as("not readable")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreate() {
    when(this.ruleRepository.create(any())).thenReturn("7");

    assertThat(this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.ALIAS, "a=1"))
        .as("identifier")
        .isEqualTo("7");
    ArgumentCaptor<RedirectRule> stored = ArgumentCaptor.forClass(RedirectRule.class);
    verify(this.ruleRepository).create(stored.capture());
    assertThat(stored.getValue())
        .as("stored rule")
        .isEqualTo(
            RedirectRule.builder()
                .siteId(SITE)
                .source("/kurz")
                .matchType(RedirectMatchType.EXACT)
                .target(RedirectTarget.entry(ENTRY, "a=1"))
                .status(RedirectStatus.ALIAS)
                .build());
    verify(this.publisher).republish(SITE);
  }

  @Test
  void testCreateWithoutSite() {
    when(this.siteRepository.findSiteOf(ENTRY)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.ALIAS, null))
        .as("no site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testCreateWithoutSiteChecksTheWriteRightFirst() {
    when(this.siteRepository.findSiteOf(ENTRY)).thenReturn(Optional.empty());
    when(this.entryAccess.isEntryWritable(ENTRY)).thenReturn(false);

    assertThatThrownBy(() -> this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.ALIAS, null))
        .as("no site, not writable")
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("Not allowed to change the entry");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreateNeedsTheWriteRight() {
    when(this.entryAccess.isEntryWritable(ENTRY)).thenReturn(false);

    assertThatThrownBy(() -> this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.ALIAS, null))
        .as("not writable")
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("Not allowed to change the entry");
    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  void testCreateLockedByOther() {
    when(this.entryAccess.isEntryLockedByOther(ENTRY)).thenReturn(true);

    assertThatThrownBy(() -> this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.ALIAS, null))
        .as("locked")
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("The entry is locked by another user");
  }

  @Test
  void testCreateWithTheRightOfTheSiteIgnoresTheLock() {
    when(this.accessControl.isAllowManageRedirects(SITE)).thenReturn(true);
    when(this.entryAccess.isEntryLockedByOther(ENTRY)).thenReturn(true);
    when(this.ruleRepository.create(any())).thenReturn("7");

    assertThat(this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.ALIAS, null))
        .as("site right")
        .isEqualTo("7");
  }

  @Test
  void testCreateRejectsOtherStatuses() {
    assertThatThrownBy(
            () ->
                this.storeUseCase().create(ENTRY, "/kurz", RedirectStatus.TEMPORARY_REDIRECT, null))
        .as("307")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreateRejectsACollision() {
    when(this.ruleRepository.findActiveBySource(SITE, "/kurz"))
        .thenReturn(List.of(rule("3", "99")));

    assertThatThrownBy(
            () -> this.storeUseCase().create(ENTRY, "/Kurz/", RedirectStatus.ALIAS, null))
        .as("collision")
        .isInstanceOf(RedirectRuleCollisionException.class);
    verify(this.ruleRepository, never()).deactivate(anyString(), any());
    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDelete() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.of(rule("7", ENTRY)));

    this.deleteUseCase().delete(ENTRY, "7");

    verify(this.ruleRepository).remove("7");
    verify(this.publisher).republish(SITE);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeleteOfARuleOfAnotherEntry() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.of(rule("7", "99")));

    assertThatThrownBy(() -> this.deleteUseCase().delete(ENTRY, "7"))
        .as("other entry")
        .isInstanceOf(RedirectNotFoundException.class);
    verify(this.ruleRepository, never()).remove(anyString());
  }

  @Test
  void testDeleteOfAMissingRuleChecksTheWriteRightFirst() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.empty());
    when(this.entryAccess.isEntryWritable(ENTRY)).thenReturn(false);

    assertThatThrownBy(() -> this.deleteUseCase().delete(ENTRY, "7"))
        .as("missing rule, not writable")
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("Not allowed to change the entry");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeleteNeedsTheWriteRight() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.of(rule("7", ENTRY)));
    when(this.entryAccess.isEntryWritable(ENTRY)).thenReturn(false);

    assertThatThrownBy(() -> this.deleteUseCase().delete(ENTRY, "7"))
        .as("not writable")
        .isInstanceOf(AccessDeniedException.class);
    verify(this.ruleRepository, never()).remove(anyString());
  }
}
