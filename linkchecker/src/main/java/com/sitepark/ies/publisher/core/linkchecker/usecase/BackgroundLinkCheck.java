package com.sitepark.ies.publisher.core.linkchecker.usecase;

import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerBackgroundExecution;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerConfig;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerLink;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerLinkFilter;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.LinkCheckerResultItem;
import com.sitepark.ies.publisher.core.linkchecker.domain.entity.StatusType;
import com.sitepark.ies.publisher.core.linkchecker.domain.exception.AccessDeniedException;
import com.sitepark.ies.publisher.core.linkchecker.domain.exception.LinkCheckerDisabledException;
import com.sitepark.ies.publisher.core.linkchecker.port.AccessControl;
import com.sitepark.ies.publisher.core.linkchecker.port.LinkChecker;
import com.sitepark.ies.publisher.core.linkchecker.port.LinkCheckerBackgroundExecutor;
import com.sitepark.ies.publisher.core.linkchecker.port.LinkCheckerConfigStore;
import com.sitepark.ies.publisher.core.linkchecker.port.PublishedExternalLinkRepository;
import com.sitepark.ies.publisher.core.linkchecker.service.LinkCheckerExcludesPatternMatcher;
import jakarta.inject.Inject;
import java.util.List;

/**
 * Use case that schedules a link check of the published external links as an asynchronous
 * background execution.
 */
public class BackgroundLinkCheck {

  private final AccessControl accessControl;
  private final LinkChecker linkChecker;
  private final LinkCheckerBackgroundExecutor linkCheckerBackgroundExecutor;
  private final PublishedExternalLinkRepository publishedExternalLinkRepository;
  private final LinkCheckerConfigStore linkCheckerConfigStore;

  /**
   * Creates the use case with its required dependencies.
   *
   * @param accessControl checks whether the current user may run the link checker
   * @param linkChecker performs the actual check of a single link
   * @param linkCheckerBackgroundExecutor runs the link check as a background execution
   * @param publishedExternalLinkRepository provides the links to check and stores their results
   * @param linkCheckerConfigStore provides the current link checker configuration
   */
  @Inject
  public BackgroundLinkCheck(
      AccessControl accessControl,
      LinkChecker linkChecker,
      LinkCheckerBackgroundExecutor linkCheckerBackgroundExecutor,
      PublishedExternalLinkRepository publishedExternalLinkRepository,
      LinkCheckerConfigStore linkCheckerConfigStore) {
    this.accessControl = accessControl;
    this.linkChecker = linkChecker;
    this.linkCheckerBackgroundExecutor = linkCheckerBackgroundExecutor;
    this.publishedExternalLinkRepository = publishedExternalLinkRepository;
    this.linkCheckerConfigStore = linkCheckerConfigStore;
  }

  /**
   * Check the links with the help of a background operation
   *
   * @return BackgroundExecution ID that can be used to track the progress
   */
  public String backgroundLinkCheck() {
    return backgroundLinkCheck(LinkCheckerLinkFilter.builder().build());
  }

  /**
   * Check the links with the help of a background operation
   *
   * @param filter restricts the set of links to be checked
   * @return BackgroundExecution ID that can be used to track the progress
   */
  public String backgroundLinkCheck(LinkCheckerLinkFilter filter) {
    return this.start(filter, LinkCheckerBackgroundExecution.builder());
  }

  /**
   * Checks all links for a scheduled task with the help of a background operation.
   *
   * @param taskId the id of the scheduled task that starts the check
   * @param onFinished runs once the check ended, whether it was done, failed or canceled
   * @return BackgroundExecution ID that can be used to track the progress
   * @throws LinkCheckerDisabledException if the link checker is disabled; then {@code onFinished}
   *     does not run
   */
  public String backgroundLinkCheck(String taskId, Runnable onFinished) {
    return this.start(
        LinkCheckerLinkFilter.builder().build(),
        LinkCheckerBackgroundExecution.builder().taskId(taskId).onFinished(onFinished));
  }

  private String start(
      LinkCheckerLinkFilter filter, LinkCheckerBackgroundExecution.Builder builder) {

    if (!this.accessControl.isAllowRunLinkChecker()) {
      throw new AccessDeniedException("Not allowed to run link checker");
    }

    LinkCheckerConfig config = this.linkCheckerConfigStore.get();

    if (!config.isEnabled()) {
      throw new LinkCheckerDisabledException("Link checker is disabled");
    }

    LinkCheckerExcludesPatternMatcher linkCheckerExcludesPatternMatcher =
        new LinkCheckerExcludesPatternMatcher(config.getExcludes());

    this.publishedExternalLinkRepository.cleanupUnusedLinks();

    List<LinkCheckerLink> linksToCheck = this.publishedExternalLinkRepository.getLinks(filter);

    LinkCheckerBackgroundExecution execution =
        builder
            .parallel(config.getParallel())
            .topic("publisher", "link-checker")
            .links(linksToCheck)
            .operation(
                link -> {
                  if (linkCheckerExcludesPatternMatcher.isExcluded(link.getUrl())) {
                    this.publishedExternalLinkRepository.updateCheckResult(
                        link.getHash(),
                        LinkCheckerResultItem.builder().status(StatusType.IGNORED).build());
                    return;
                  }
                  LinkCheckerLink linkWithTimeout =
                      link.toBuilder().timeout(config.getTimeout()).build();
                  LinkCheckerResultItem result = this.linkChecker.checkLink(linkWithTimeout);
                  this.publishedExternalLinkRepository.updateCheckResult(
                      linkWithTimeout.getHash(), result);
                })
            .build();

    return this.linkCheckerBackgroundExecutor.execute(execution);
  }
}
