package com.sitepark.ies.publisher.core.redirect.domain.value;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RedirectTargetTest {

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testEntry() {
    RedirectTarget target = RedirectTarget.entry("42");
    assertThat(target.isEntry()).as("is entry").isTrue();
    assertThat(target.entryId()).as("entry ID").isEqualTo("42");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testUrl() {
    RedirectTarget target = RedirectTarget.url("https://example.org");
    assertThat(target.isEntry()).as("is entry").isFalse();
    assertThat(target.url()).as("URL").isEqualTo("https://example.org");
  }

  @Test
  @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
  void testEntryWithQueryString() {
    RedirectTarget target = RedirectTarget.entry("42", "tab=2");
    assertThat(target.isEntry()).as("is entry").isTrue();
    assertThat(target.queryString()).as("query string").isEqualTo("tab=2");
  }

  @Test
  void testEntryFactoryRemovesLeadingQuestionMark() {
    assertThat(RedirectTarget.entry("42", " ?tab=2 ").queryString())
        .as("query string")
        .isEqualTo("tab=2");
  }

  @Test
  void testEntryFactoryTreatsBlankQueryStringAsNone() {
    assertThat(RedirectTarget.entry("42", " ? ").queryString()).as("query string").isNull();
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
    assertThatThrownBy(() -> RedirectTarget.entry("42", query))
        .as("too long query string")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testNeitherEntryNorUrlIsRejected() {
    assertThatThrownBy(() -> new RedirectTarget(null, null))
        .as("neither set")
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void testBothEntryAndUrlIsRejected() {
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
  void testBlankEntryIsRejected() {
    assertThatThrownBy(() -> RedirectTarget.entry(""))
        .as("blank entry")
        .isInstanceOf(IllegalArgumentException.class);
  }
}
