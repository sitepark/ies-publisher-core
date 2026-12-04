package com.sitepark.ies.publisher.core.redirect.usecase;

import com.sitepark.ies.publisher.core.redirect.port.RedirectConfigStore;
import com.sitepark.ies.publisher.core.redirect.port.RedirectRuleRepository;
import com.sitepark.ies.publisher.core.redirect.port.RedirectTargetRepository;
import com.sitepark.ies.publisher.core.redirect.port.SiteRepository;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Use case of the daily clean-up of the redirects.
 *
 * <p>A rule whose target article was deleted is deactivated: it can no longer lead anywhere, and
 * the rule file leaves it out already. A rule that has been deactivated for longer than the
 * retention of the installation is deleted. Groups are never deleted.
 *
 * <p>Deactivated rules are not in the rule file, so the clean-up publishes nothing. This is a
 * system task, it checks no access rights.
 */
public class CleanUpRedirectRules {

  /** The most target articles looked up at once. */
  static final int CHUNK_SIZE = 500;

  private final SiteRepository siteRepository;
  private final RedirectRuleRepository ruleRepository;
  private final RedirectTargetRepository targetRepository;
  private final RedirectConfigStore configStore;

  /**
   * Creates the use case.
   *
   * @param siteRepository provides the sites with redirects
   * @param ruleRepository loads, deactivates and deletes the rules
   * @param targetRepository tells which target articles still exist
   * @param configStore provides the retention of deactivated rules
   */
  @Inject
  public CleanUpRedirectRules(
      SiteRepository siteRepository,
      RedirectRuleRepository ruleRepository,
      RedirectTargetRepository targetRepository,
      RedirectConfigStore configStore) {
    this.siteRepository = siteRepository;
    this.ruleRepository = ruleRepository;
    this.targetRepository = targetRepository;
    this.configStore = configStore;
  }

  /**
   * Cleans up the redirects of all sites.
   *
   * @param now the time of the clean-up, also the deactivation time of the rules it deactivates
   * @return how many rules were deactivated and deleted
   */
  public Result cleanUp(Instant now) {
    int deactivated = 0;
    for (String siteId : this.siteRepository.findAll()) {
      deactivated += this.deactivateWithoutTarget(siteId, now);
    }
    Instant before = now.minus(this.configStore.get().retention());
    int removed = this.ruleRepository.removeDeactivatedBefore(before);
    return new Result(deactivated, removed);
  }

  private int deactivateWithoutTarget(String siteId, Instant now) {
    Map<String, List<String>> rulesByArticle =
        this.ruleRepository.findActiveBySite(siteId).stream()
            .filter(rule -> rule.target().isArticle())
            .collect(
                Collectors.groupingBy(
                    rule -> Objects.requireNonNull(rule.target().articleId()),
                    LinkedHashMap::new,
                    Collectors.mapping(
                        rule -> Objects.requireNonNull(rule.id()), Collectors.toList())));
    List<String> articles = List.copyOf(rulesByArticle.keySet());
    int deactivated = 0;
    for (int from = 0; from < articles.size(); from += CHUNK_SIZE) {
      List<String> chunk = articles.subList(from, Math.min(from + CHUNK_SIZE, articles.size()));
      Set<String> existing = this.targetRepository.findPublishedChannels(chunk).keySet();
      for (String article : chunk) {
        if (!existing.contains(article)) {
          for (String ruleId : rulesByArticle.getOrDefault(article, List.of())) {
            this.ruleRepository.deactivate(ruleId, now);
            deactivated++;
          }
        }
      }
    }
    return deactivated;
  }

  /**
   * What a clean-up did.
   *
   * @param deactivated the number of rules deactivated because their target article is deleted
   * @param removed the number of rules deleted because they were deactivated too long ago
   */
  public record Result(int deactivated, int removed) {}
}
