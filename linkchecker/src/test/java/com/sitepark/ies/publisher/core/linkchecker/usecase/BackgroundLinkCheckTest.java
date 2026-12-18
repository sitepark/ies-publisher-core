package com.sitepark.ies.publisher.core.linkchecker.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerBackgroundExecution;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerConfig;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerExcludePattern;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerExcludePatternType;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerLink;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerResultItem;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.StatusType;
import com.sitepark.ies.publisher.core.linkchecker.domain.exception.AccessDeniedException;
import com.sitepark.ies.publisher.core.linkchecker.domain.exception.LinkCheckerDisabledException;
import com.sitepark.ies.publisher.core.linkchecker.port.AccessControl;
import com.sitepark.ies.publisher.core.linkchecker.port.LinkChecker;
import com.sitepark.ies.publisher.core.linkchecker.port.LinkCheckerBackgroundExecutor;
import com.sitepark.ies.publisher.core.linkchecker.port.LinkCheckerConfigStore;
import com.sitepark.ies.publisher.core.linkchecker.port.PublishedExternalLinkRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class BackgroundLinkCheckTest {

  @Test
  void testAccessDenied() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowRunLinkChecker()).thenReturn(false);
    BackgroundLinkCheck useCase = new BackgroundLinkCheck(accessControl, null, null, null, null);
    assertThrows(AccessDeniedException.class, useCase::backgroundLinkCheck);
  }

  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  @Test
  void testBackgroundLinkCheck() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowRunLinkChecker()).thenReturn(true);
    PublishedExternalLinkRepository publishedExternalLinkRepository = mock();
    LinkCheckerConfigStore linkCheckerConfigStore = mock();
    LinkCheckerConfig config =
        LinkCheckerConfig.builder()
            .enabled(true)
            .exclude(new LinkCheckerExcludePattern(LinkCheckerExcludePatternType.CONTAINS, "test"))
            .parallel(1)
            .build();

    when(linkCheckerConfigStore.get()).thenReturn(config);

    List<LinkCheckerLink> links =
        List.of(
            LinkCheckerLink.builder().hash("hash1").url("https://www.test.com").build(),
            LinkCheckerLink.builder().hash("hash2").url("https://www.sitepark.com").build());
    when(publishedExternalLinkRepository.getLinks()).thenReturn(links);

    LinkChecker linkChecker = mock();
    when(linkChecker.checkLink(any()))
        .thenReturn(LinkCheckerResultItem.builder().status(StatusType.OK).build());

    LinkCheckerBackgroundExecutor linkCheckerBackgroundExecutor = mock();
    when(linkCheckerBackgroundExecutor.execute(any(LinkCheckerBackgroundExecution.class)))
        .thenAnswer(
            args -> {
              LinkCheckerBackgroundExecution execution = args.getArgument(0);
              for (LinkCheckerLink link : links) {
                execution.getOperation().accept(link);
              }
              return "123";
            });

    BackgroundLinkCheck useCase =
        new BackgroundLinkCheck(
            accessControl,
            linkChecker,
            linkCheckerBackgroundExecutor,
            publishedExternalLinkRepository,
            linkCheckerConfigStore);

    useCase.backgroundLinkCheck();

    verify(publishedExternalLinkRepository, times(1)).cleanupUnusedLinks();
    verify(publishedExternalLinkRepository, never())
        .updateCheckResult("hash1", LinkCheckerResultItem.builder().status(StatusType.OK).build());
    verify(publishedExternalLinkRepository)
        .updateCheckResult("hash2", LinkCheckerResultItem.builder().status(StatusType.OK).build());
    verify(linkChecker)
        .checkLink(LinkCheckerLink.builder().hash("hash2").url("https://www.sitepark.com").build());
  }

  @SuppressWarnings({"PMD.UnitTestContainsTooManyAsserts", "PMD.LawOfDemeter"})
  @Test
  void testBackgroundLinkCheckOfATask() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowRunLinkChecker()).thenReturn(true);
    PublishedExternalLinkRepository publishedExternalLinkRepository = mock();
    LinkCheckerConfigStore linkCheckerConfigStore = mock();
    when(linkCheckerConfigStore.get())
        .thenReturn(LinkCheckerConfig.builder().enabled(true).parallel(2).build());
    LinkCheckerBackgroundExecutor linkCheckerBackgroundExecutor = mock();
    when(linkCheckerBackgroundExecutor.execute(any(LinkCheckerBackgroundExecution.class)))
        .thenReturn("123");
    Runnable onFinished = () -> {};

    BackgroundLinkCheck useCase =
        new BackgroundLinkCheck(
            accessControl,
            mock(),
            linkCheckerBackgroundExecutor,
            publishedExternalLinkRepository,
            linkCheckerConfigStore);

    assertEquals("123", useCase.backgroundLinkCheck("7", onFinished), "execution id");
    ArgumentCaptor<LinkCheckerBackgroundExecution> execution =
        ArgumentCaptor.forClass(LinkCheckerBackgroundExecution.class);
    verify(linkCheckerBackgroundExecutor).execute(execution.capture());
    assertEquals(
        List.of(Optional.of("7"), Optional.of(onFinished)),
        List.of(execution.getValue().getTaskId(), execution.getValue().getOnFinished()),
        "the execution must know its task and callback");
  }

  @Test
  void testDisabledLinkCheckerOfATask() {
    AccessControl accessControl = mock();
    when(accessControl.isAllowRunLinkChecker()).thenReturn(true);
    LinkCheckerConfigStore linkCheckerConfigStore = mock();
    when(linkCheckerConfigStore.get()).thenReturn(LinkCheckerConfig.builder().build());
    BackgroundLinkCheck useCase =
        new BackgroundLinkCheck(accessControl, null, null, null, linkCheckerConfigStore);

    assertThrows(
        LinkCheckerDisabledException.class, () -> useCase.backgroundLinkCheck("7", () -> {}));
  }
}
