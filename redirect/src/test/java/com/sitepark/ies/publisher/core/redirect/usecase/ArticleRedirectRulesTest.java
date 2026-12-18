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
import com.sitepark.ies.publisher.core.redirect.domain.value.ArticleRedirectRules;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectMatchType;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectStatus;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.ArticleAccess;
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
class ArticleRedirectRulesTest {

  private static final String ARTICLE = "42";
  private static final String SITE = "1";

  private AccessControl accessControl;
  private ArticleAccess articleAccess;
  private SiteRepository siteRepository;
  private RedirectRuleRepository ruleRepository;
  private RedirectPublisher publisher;

  @BeforeEach
  void setUp() {
    this.accessControl = mock();
    this.articleAccess = mock();
    this.siteRepository = mock();
    this.ruleRepository = mock();
    this.publisher = mock();
    when(this.articleAccess.isAllowReadArticle(ARTICLE)).thenReturn(true);
    when(this.articleAccess.isAllowWriteArticle(ARTICLE)).thenReturn(true);
    when(this.siteRepository.findSiteOf(ARTICLE)).thenReturn(Optional.of(SITE));
  }

  private GetArticleRedirectRules getUseCase() {
    return new GetArticleRedirectRules(
        this.accessControl, this.articleAccess, this.siteRepository, this.ruleRepository);
  }

  private StoreArticleRedirectRule storeUseCase() {
    return new StoreArticleRedirectRule(
        this.accessControl,
        this.articleAccess,
        this.siteRepository,
        this.ruleRepository,
        this.publisher);
  }

  private DeleteArticleRedirectRule deleteUseCase() {
    return new DeleteArticleRedirectRule(
        this.accessControl, this.articleAccess, this.ruleRepository, this.publisher);
  }

  private static RedirectRule rule(String id, String articleId) {
    return RedirectRule.builder()
        .id(id)
        .siteId(SITE)
        .source("/old")
        .target(RedirectTarget.article(articleId))
        .build();
  }

  @Test
  void testGetReturnsTheRulesTheSiteAndTheRight() {
    when(this.ruleRepository.findByTargetArticle(ARTICLE)).thenReturn(List.of(rule("7", ARTICLE)));

    assertThat(this.getUseCase().get(ARTICLE))
        .as("rules of the article")
        .isEqualTo(new ArticleRedirectRules(SITE, true, List.of(rule("7", ARTICLE))));
  }

  @Test
  void testGetWithoutSiteIsReadOnly() {
    when(this.siteRepository.findSiteOf(ARTICLE)).thenReturn(Optional.empty());

    assertThat(this.getUseCase().get(ARTICLE))
        .as("no site")
        .isEqualTo(new ArticleRedirectRules(null, false, List.of()));
  }

  @Test
  void testGetLockedByOtherIsReadOnly() {
    when(this.articleAccess.isLockedByOther(ARTICLE)).thenReturn(true);

    assertThat(this.getUseCase().get(ARTICLE).writable()).as("locked").isFalse();
  }

  @Test
  void testGetWithTheRightOfTheSiteIsWritable() {
    when(this.articleAccess.isAllowWriteArticle(ARTICLE)).thenReturn(false);
    when(this.accessControl.isAllowManageRedirects(SITE)).thenReturn(true);

    assertThat(this.getUseCase().get(ARTICLE).writable()).as("site right").isTrue();
  }

  @Test
  void testGetNeedsTheReadRight() {
    when(this.articleAccess.isAllowReadArticle(ARTICLE)).thenReturn(false);

    assertThatThrownBy(() -> this.getUseCase().get(ARTICLE))
        .as("not readable")
        .isInstanceOf(AccessDeniedException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreate() {
    when(this.ruleRepository.create(any())).thenReturn("7");

    assertThat(this.storeUseCase().create(ARTICLE, "/kurz", RedirectStatus.ALIAS, "a=1"))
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
                .target(RedirectTarget.article(ARTICLE, "a=1"))
                .status(RedirectStatus.ALIAS)
                .build());
    verify(this.publisher).republish(SITE);
  }

  @Test
  void testCreateWithoutSite() {
    when(this.siteRepository.findSiteOf(ARTICLE)).thenReturn(Optional.empty());

    assertThatThrownBy(
            () -> this.storeUseCase().create(ARTICLE, "/kurz", RedirectStatus.ALIAS, null))
        .as("no site")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreateNeedsTheWriteRight() {
    when(this.articleAccess.isAllowWriteArticle(ARTICLE)).thenReturn(false);

    assertThatThrownBy(
            () -> this.storeUseCase().create(ARTICLE, "/kurz", RedirectStatus.ALIAS, null))
        .as("not writable")
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("Not allowed to change the article");
    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  void testCreateLockedByOther() {
    when(this.articleAccess.isLockedByOther(ARTICLE)).thenReturn(true);

    assertThatThrownBy(
            () -> this.storeUseCase().create(ARTICLE, "/kurz", RedirectStatus.ALIAS, null))
        .as("locked")
        .isInstanceOf(AccessDeniedException.class)
        .hasMessage("The article is locked by another user");
  }

  @Test
  void testCreateWithTheRightOfTheSiteIgnoresTheLock() {
    when(this.accessControl.isAllowManageRedirects(SITE)).thenReturn(true);
    when(this.articleAccess.isLockedByOther(ARTICLE)).thenReturn(true);
    when(this.ruleRepository.create(any())).thenReturn("7");

    assertThat(this.storeUseCase().create(ARTICLE, "/kurz", RedirectStatus.ALIAS, null))
        .as("site right")
        .isEqualTo("7");
  }

  @Test
  void testCreateRejectsOtherStatuses() {
    assertThatThrownBy(
            () ->
                this.storeUseCase()
                    .create(ARTICLE, "/kurz", RedirectStatus.TEMPORARY_REDIRECT, null))
        .as("307")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testCreateRejectsACollision() {
    when(this.ruleRepository.findActiveBySource(SITE, "/kurz"))
        .thenReturn(List.of(rule("3", "99")));

    assertThatThrownBy(
            () -> this.storeUseCase().create(ARTICLE, "/Kurz/", RedirectStatus.ALIAS, null))
        .as("collision")
        .isInstanceOf(RedirectRuleCollisionException.class);
    verify(this.ruleRepository, never()).deactivate(anyString(), any());
    verify(this.ruleRepository, never()).create(any());
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDelete() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.of(rule("7", ARTICLE)));

    this.deleteUseCase().delete(ARTICLE, "7");

    verify(this.ruleRepository).remove("7");
    verify(this.publisher).republish(SITE);
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeleteOfARuleOfAnotherArticle() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.of(rule("7", "99")));

    assertThatThrownBy(() -> this.deleteUseCase().delete(ARTICLE, "7"))
        .as("other article")
        .isInstanceOf(RedirectNotFoundException.class);
    verify(this.ruleRepository, never()).remove(anyString());
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeleteNeedsTheWriteRight() {
    when(this.ruleRepository.get("7")).thenReturn(Optional.of(rule("7", ARTICLE)));
    when(this.articleAccess.isAllowWriteArticle(ARTICLE)).thenReturn(false);

    assertThatThrownBy(() -> this.deleteUseCase().delete(ARTICLE, "7"))
        .as("not writable")
        .isInstanceOf(AccessDeniedException.class);
    verify(this.ruleRepository, never()).remove(anyString());
  }
}
