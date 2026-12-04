package com.sitepark.ies.publisher.core.redirect.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetState;
import com.sitepark.ies.publisher.core.redirect.domain.value.RedirectTargetStatus;
import com.sitepark.ies.publisher.core.redirect.port.AccessControl;
import com.sitepark.ies.publisher.core.redirect.port.RedirectTargetRepository;
import com.sitepark.ies.sharedkernel.security.AccessDeniedException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class GetRedirectTargetStatesTest {

  private static AccessControl allowed() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowManageRedirects(anyString())).thenReturn(true);
    return accessControl;
  }

  @Test
  void testStatesInTheOrderAskedForEachOnce() {
    RedirectTargetRepository repository = mock();
    when(repository.findStatus(any(), anyCollection()))
        .thenReturn(Map.of("2", RedirectTargetStatus.OFFLINE, "1", RedirectTargetStatus.ONLINE));

    List<RedirectTargetState> states =
        new GetRedirectTargetStates(allowed(), repository).get("7", List.of("2", "1", "2"));

    assertThat(states)
        .as("states of 2 and 1")
        .containsExactly(
            new RedirectTargetState("2", RedirectTargetStatus.OFFLINE),
            new RedirectTargetState("1", RedirectTargetStatus.ONLINE));
  }

  @Test
  void testAsksTheRepositoryForEachArticleOnce() {
    RedirectTargetRepository repository = mock();
    when(repository.findStatus(any(), anyCollection())).thenReturn(Map.of());

    new GetRedirectTargetStates(allowed(), repository).get("7", List.of("2", "1", "2"));

    verify(repository).findStatus("7", Set.of("1", "2"));
  }

  @Test
  void testUnknownArticleIsMissing() {
    RedirectTargetRepository repository = mock();
    when(repository.findStatus(any(), anyCollection())).thenReturn(Map.of());

    assertThat(new GetRedirectTargetStates(allowed(), repository).get("7", List.of("3")))
        .as("article the repository does not know")
        .containsExactly(new RedirectTargetState("3", RedirectTargetStatus.MISSING));
  }

  @Test
  void testNoArticles() {
    RedirectTargetRepository repository = mock();

    assertThat(new GetRedirectTargetStates(allowed(), repository).get("7", List.of()))
        .as("no articles asked for")
        .isEmpty();
  }

  @Test
  void testNoArticlesDoesNotAskTheRepository() {
    RedirectTargetRepository repository = mock();

    new GetRedirectTargetStates(allowed(), repository).get("7", List.of());

    verifyNoInteractions(repository);
  }

  @Test
  void testTooManyArticles() {
    List<String> ids =
        IntStream.rangeClosed(0, GetRedirectTargetStates.MAX_ARTICLES)
            .mapToObj(String::valueOf)
            .toList();
    GetRedirectTargetStates useCase = new GetRedirectTargetStates(allowed(), mock());

    assertThatThrownBy(() -> useCase.get("7", ids))
        .as("more articles than allowed")
        .isInstanceOf(InvalidRedirectRuleException.class);
  }

  @Test
  void testAccessDenied() {
    AccessControl accessControl = mock();
    GetRedirectTargetStates useCase = new GetRedirectTargetStates(accessControl, mock());

    assertThatThrownBy(() -> useCase.get("7", List.of("1")))
        .as("user may not manage the redirects")
        .isInstanceOf(AccessDeniedException.class);
  }
}
