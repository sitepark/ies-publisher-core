package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetState;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetStatus;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectTargetRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class GetRedirectTargetStatesTest {

  private static final String SITE = "7";

  private static AccessControl allowed() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowManageRedirects(anyString())).thenReturn(true);
    return accessControl;
  }

  private static SiteRepository carriers(String... carriers) {
    SiteRepository siteRepository = mock();
    when(siteRepository.findCarriers(SITE)).thenReturn(List.of(carriers));
    return siteRepository;
  }

  /** A repository that knows the channels of the given articles, every other article is missing. */
  private static RedirectTargetRepository published(Map<String, Set<String>> channels) {
    return (Collection<String> articleIds) ->
        articleIds.stream()
            .filter(channels::containsKey)
            .collect(Collectors.toUnmodifiableMap(Function.identity(), channels::get));
  }

  private static List<RedirectTargetState> states(
      SiteRepository siteRepository, Map<String, Set<String>> channels, String... articles) {
    return new GetRedirectTargetStates(allowed(), siteRepository, published(channels))
        .get(SITE, List.of(articles));
  }

  @Test
  void testOnlineInEveryChannelOfTheCarriers() {
    Map<String, Set<String>> channels =
        Map.of(
            "c1", Set.of("1"),
            "c2", Set.of("2"),
            "10", Set.of("1", "2", "3"),
            "11", Set.of("1"),
            "12", Set.of());

    assertThat(states(carriers("c1", "c2"), channels, "10", "11", "12", "13"))
        .as("online in all carrier channels, offline in some or none, missing")
        .containsExactly(
            new RedirectTargetState("10", RedirectTargetStatus.ONLINE),
            new RedirectTargetState("11", RedirectTargetStatus.OFFLINE),
            new RedirectTargetState("12", RedirectTargetStatus.OFFLINE),
            new RedirectTargetState("13", RedirectTargetStatus.MISSING));
  }

  @Test
  void testWithoutPublishedCarrierAnyChannel() {
    Map<String, Set<String>> channels = Map.of("c1", Set.of(), "10", Set.of("4"), "11", Set.of());

    assertThat(states(carriers("c1"), channels, "10", "11"))
        .as("published anywhere while the carrier is not published")
        .containsExactly(
            new RedirectTargetState("10", RedirectTargetStatus.ONLINE),
            new RedirectTargetState("11", RedirectTargetStatus.OFFLINE));
  }

  @Test
  void testWithoutCarrierAnyChannel() {
    assertThat(states(carriers(), Map.of("10", Set.of("4")), "10"))
        .as("published anywhere while the site has no carrier")
        .containsExactly(new RedirectTargetState("10", RedirectTargetStatus.ONLINE));
  }

  @Test
  void testEachArticleOnceInTheOrderAskedFor() {
    Map<String, Set<String>> channels = Map.of("1", Set.of("4"), "2", Set.of());

    assertThat(states(carriers(), channels, "2", "1", "2"))
        .as("states of 2 and 1")
        .containsExactly(
            new RedirectTargetState("2", RedirectTargetStatus.OFFLINE),
            new RedirectTargetState("1", RedirectTargetStatus.ONLINE));
  }

  @Test
  void testNoArticles() {
    RedirectTargetRepository repository = mock();

    assertThat(new GetRedirectTargetStates(allowed(), carriers(), repository).get(SITE, List.of()))
        .as("no articles asked for")
        .isEmpty();
  }

  @Test
  void testNoArticlesDoesNotAskTheRepository() {
    RedirectTargetRepository repository = mock();

    new GetRedirectTargetStates(allowed(), carriers(), repository).get(SITE, List.of());

    verifyNoInteractions(repository);
  }

  @Test
  void testTooManyArticles() {
    List<String> ids =
        IntStream.rangeClosed(0, GetRedirectTargetStates.MAX_ARTICLES)
            .mapToObj(String::valueOf)
            .toList();
    GetRedirectTargetStates useCase = new GetRedirectTargetStates(allowed(), carriers(), mock());

    assertThatThrownBy(() -> useCase.get(SITE, ids))
        .as("more articles than allowed")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testAccessDenied() {
    GetRedirectTargetStates useCase = new GetRedirectTargetStates(mock(), carriers(), mock());

    assertThatThrownBy(() -> useCase.get(SITE, List.of("1")))
        .as("user may not manage the redirects")
        .isInstanceOf(AccessDeniedException.class);
  }
}
