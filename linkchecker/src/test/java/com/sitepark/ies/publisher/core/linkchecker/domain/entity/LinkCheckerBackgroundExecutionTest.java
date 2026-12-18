package com.sitepark.ies.publisher.core.linkchecker.domain.entity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.jparams.verifier.tostring.NameStyle;
import com.jparams.verifier.tostring.ToStringVerifier;
import java.util.List;
import java.util.Optional;
import nl.jqno.equalsverifier.EqualsVerifier;
import org.junit.jupiter.api.Test;

class LinkCheckerBackgroundExecutionTest {

  @Test
  void testEquals() {
    EqualsVerifier.forClass(LinkCheckerBackgroundExecution.class).verify();
  }

  @Test
  void testToString() {
    ToStringVerifier.forClass(LinkCheckerBackgroundExecution.class)
        .withClassName(NameStyle.SIMPLE_NAME)
        .verify();
  }

  @Test
  void testMissingTopic() {
    assertThrows(
        IllegalStateException.class, () -> LinkCheckerBackgroundExecution.builder().build());
  }

  @Test
  void testParallel() {
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder().parallel(2).topic("test").build();

    assertEquals(2, execution.getParallel(), "Unexpected parallel");
  }

  @Test
  void testTopic() {
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder().topic("topic1", "topic2").build();

    assertArrayEquals(new String[] {"topic1", "topic2"}, execution.getTopic(), "Unexpected topic");
  }

  @Test
  void testLinks() {
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder()
            .topic("test")
            .links(
                List.of(
                    LinkCheckerLink.builder().url("https://example.com").build(),
                    LinkCheckerLink.builder().url("https://example.org").build()))
            .build();

    assertEquals(
        List.of(
            LinkCheckerLink.builder().url("https://example.com").build(),
            LinkCheckerLink.builder().url("https://example.org").build()),
        execution.getLinks(),
        "Unexpected links");
  }

  @Test
  void testOperation() {
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder().topic("test").operation(link -> {}).build();

    assertNotNull(execution.getOperation(), "operation not set");
  }

  @Test
  void testWithoutTask() {
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder().topic("test").build();

    assertEquals(Optional.empty(), execution.getTaskId(), "a check by a user has no task");
  }

  @Test
  void testTask() {
    Runnable onFinished = () -> {};
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder()
            .topic("test")
            .taskId("7")
            .onFinished(onFinished)
            .build()
            .toBuilder()
            .build();

    assertEquals(
        List.of(Optional.of("7"), Optional.of(onFinished)),
        List.of(execution.getTaskId(), execution.getOnFinished()),
        "task and callback must be kept");
  }

  @Test
  void testToBuilder() {
    LinkCheckerBackgroundExecution execution =
        LinkCheckerBackgroundExecution.builder()
            .parallel(2)
            .topic("topic1", "topic2")
            .link(LinkCheckerLink.builder().url("https://example.com").build())
            .build()
            .toBuilder()
            .parallel(3)
            .build();

    LinkCheckerBackgroundExecution expected =
        LinkCheckerBackgroundExecution.builder()
            .parallel(3)
            .topic("topic1", "topic2")
            .link(LinkCheckerLink.builder().url("https://example.com").build())
            .build();

    assertEquals(expected, execution, "Unexpected copy after toBuilder");
  }
}
