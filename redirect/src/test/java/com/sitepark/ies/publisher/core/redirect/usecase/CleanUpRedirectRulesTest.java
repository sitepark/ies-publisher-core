package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.entity.RedirectRule;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectConfig;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTarget;
import com.sitepark.ies.publisher.core.redirect.port.RedirectConfigStore;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectTargetRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CleanUpRedirectRulesTest {

  private static final Instant NOW = Instant.parse("2026-06-01T03:00:00Z");

  private SiteRepository siteRepository;
  private RedirectRuleRepository ruleRepository;
  private RedirectConfigStore configStore;

  @BeforeEach
  void setUp() {
    this.siteRepository = mock();
    this.ruleRepository = mock();
    this.configStore = mock();
    when(this.siteRepository.findAll()).thenReturn(List.of("1"));
    when(this.configStore.get()).thenReturn(RedirectConfig.DEFAULT);
  }

  /** A repository that knows the given articles, every other article is deleted. */
  private static RedirectTargetRepository existing(Set<String> articles) {
    return (Collection<String> articleIds) ->
        articleIds.stream()
            .filter(articles::contains)
            .collect(Collectors.toUnmodifiableMap(Function.identity(), id -> Set.of()));
  }

  private CleanUpRedirectRules useCase(RedirectTargetRepository targetRepository) {
    return new CleanUpRedirectRules(
        this.siteRepository, this.ruleRepository, targetRepository, this.configStore);
  }

  private static RedirectRule rule(String id, RedirectTarget target) {
    return RedirectRule.builder().id(id).siteId("1").source("/" + id).target(target).build();
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testRulesOfDeletedTargetsAreDeactivated() {
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(
            List.of(
                rule("r1", RedirectTarget.article("10")),
                rule("r2", RedirectTarget.article("11")),
                rule("r3", RedirectTarget.article("11")),
                rule("r4", RedirectTarget.url("https://example.com/"))));

    this.useCase(existing(Set.of("10"))).cleanUp(NOW);

    verify(this.ruleRepository).deactivate("r2", NOW);
    verify(this.ruleRepository).deactivate("r3", NOW);
  }

  @Test
  void testRulesOfExistingTargetsStayActive() {
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(
            List.of(
                rule("r1", RedirectTarget.article("10")),
                rule("r2", RedirectTarget.url("https://example.com/"))));

    this.useCase(existing(Set.of("10"))).cleanUp(NOW);

    verify(this.ruleRepository, never()).deactivate(anyString(), any());
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testDeactivatedRulesOlderThanTheRetentionAreDeleted() {
    when(this.configStore.get()).thenReturn(new RedirectConfig(30));
    when(this.ruleRepository.removeDeactivatedBefore(any())).thenReturn(4);

    CleanUpRedirectRules.Result result = this.useCase(existing(Set.of())).cleanUp(NOW);

    verify(this.ruleRepository).removeDeactivatedBefore(Instant.parse("2026-05-02T03:00:00Z"));
    assertThat(result).as("result").isEqualTo(new CleanUpRedirectRules.Result(0, 4));
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testTargetsAreLookedUpInChunks() {
    int count = CleanUpRedirectRules.CHUNK_SIZE + 1;
    when(this.ruleRepository.findActiveBySite("1"))
        .thenReturn(
            IntStream.range(0, count)
                .mapToObj(i -> rule("r" + i, RedirectTarget.article(String.valueOf(i))))
                .toList());
    List<Integer> sizes = new ArrayList<>();
    RedirectTargetRepository targetRepository =
        (Collection<String> articleIds) -> {
          sizes.add(articleIds.size());
          return Map.of();
        };

    CleanUpRedirectRules.Result result = this.useCase(targetRepository).cleanUp(NOW);

    assertThat(sizes).as("chunk sizes").containsExactly(CleanUpRedirectRules.CHUNK_SIZE, 1);
    assertThat(result.deactivated()).as("all deactivated").isEqualTo(count);
  }
}
