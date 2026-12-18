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
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testArticleWithQueryString() {
    RedirectTarget target = RedirectTarget.article("42", "tab=2");
    assertThat(target.isArticle()).as("is article").isTrue();
    assertThat(target.queryString()).as("query string").isEqualTo("tab=2");
  }

  @Test
  void testArticleFactoryRemovesLeadingQuestionMark() {
    assertThat(RedirectTarget.article("42", " ?tab=2 ").queryString())
        .as("query string")
        .isEqualTo("tab=2");
  }

  @Test
  void testArticleFactoryTreatsBlankQueryStringAsNone() {
    assertThat(RedirectTarget.article("42", " ? ").queryString()).as("query string").isNull();
  }

  @Test
  void testTargetWithoutQueryStringHasNone() {
    assertThat(new RedirectTarget("42", null).queryString()).as("query string").isNull();
  }

  @Test
  void testQueryStringForUrlIsRejected() {
    assertThatThrownBy(() -> new RedirectTarget(null, "/x", "a=1"))
        .as("query string for a URL")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testBlankQueryStringIsRejected() {
    assertThatThrownBy(() -> new RedirectTarget("42", null, " "))
        .as("blank query string")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testQueryStringWithQuestionMarkIsRejected() {
    assertThatThrownBy(() -> new RedirectTarget("42", null, "?a=1"))
        .as("leading question mark")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testTooLongQueryStringIsRejected() {
    String query = "a=" + "x".repeat(RedirectTarget.MAX_QUERY_STRING_LENGTH);
    assertThatThrownBy(() -> RedirectTarget.article("42", query))
        .as("too long query string")
        .isInstanceOf(IllegalArgumentException.class);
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
