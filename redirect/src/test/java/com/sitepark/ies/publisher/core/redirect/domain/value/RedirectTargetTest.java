package com.sitepark.ies.publisher.core.redirect.domain.value;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RedirectTargetTest {

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testArticle() {
    RedirectTarget target = RedirectTarget.article("42");
    assertThat(target.isArticle()).as("is article").isTrue();
    assertThat(target.articleId()).as("article ID").isEqualTo("42");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testUrl() {
    RedirectTarget target = RedirectTarget.url("https://example.org");
    assertThat(target.isArticle()).as("is article").isFalse();
    assertThat(target.url()).as("URL").isEqualTo("https://example.org");
  }

  @Test
  void testNeitherArticleNorUrlIsRejected() {
    assertThatThrownBy(() -> new RedirectTarget(null, null))
        .as("neither set")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testBothArticleAndUrlIsRejected() {
    assertThatThrownBy(() -> new RedirectTarget("1", "/x"))
        .as("both set")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testBlankUrlIsRejected() {
    assertThatThrownBy(() -> RedirectTarget.url(" "))
        .as("blank URL")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testBlankArticleIsRejected() {
    assertThatThrownBy(() -> RedirectTarget.article(""))
        .as("blank article")
        .isInstanceOf(IllegalArgumentException.class);
  }
}
