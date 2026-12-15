package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsSkeleton;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link Choreography#interactedBy} は、{@link Scenario#run} と同じ結果を返す（D-11） */
class ChoreographyInteractedByTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final Start<ListConversations> FROM_ENTRY =
      Start.fromEntry("basics", ENTRY, RawValues.empty());
  private static final Start<Countdown> FROM_SCENE = Start.fromScene(new Countdown.システムは数を減らす(2));

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);
  private final List<Result<?, ?>> completed = new ArrayList<>();
  private final Completion record = completed::add;

  private ListConversationsBehavior listing() {
    return new ListConversationsBehavior(actor, new ListConversationsBehavior.Deps(a -> MINE));
  }

  /** 時刻と、かかった時間のほかは、同じ */
  private static void assertSameOutcome(Result<?, ?> actual, Result<?, ?> expected) {
    assertThat(actual.getClass()).isEqualTo(expected.getClass());
    assertThat(actual.id()).isEqualTo(expected.id());
    assertThat(actual.usecase()).isEqualTo(expected.usecase());
    assertThat(actual.actor()).isSameAs(expected.actor());
    assertThat(actual.start()).isEqualTo(expected.start());
    assertThat(actual.performed()).isEqualTo(expected.performed());
    if (actual instanceof Result.Failure<?, ?> failure) {
      var reason = failure.reason();
      var expectedReason = ((Result.Failure<?, ?>) expected).reason();
      assertThat(reason.getClass()).isEqualTo(expectedReason.getClass());
    }
  }

  // ---- 長いほう（id と、完了の受け口を渡す）

  @Test
  void 長いほう_入口から_成功は_Scenario_runと同じ() {
    var result = listing().interactedBy(actor, FROM_ENTRY, "given-id", record);

    assertThat(result).isInstanceOf(Result.Success.class);
    var success = (Result.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.last()).isEqualTo(Context.just(new ListConversations.システムは会話の一覧を表示する(MINE)));
    assertThat(success.last().course()).isEqualTo(Course.goals);
    assertThat(success.id()).isEqualTo("given-id");
    assertThat(success.start()).isEqualTo(FROM_ENTRY);
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(result);

    var expected = new Scenario().run("given-id", actor, listing(), FROM_ENTRY, Completion.NONE);
    assertSameOutcome(result, expected);
  }

  @Test
  void 長いほう_シーンから_成功は_Scenario_runと同じ() {
    var behavior = new CountdownBehavior();
    var result = behavior.interactedBy(actor, FROM_SCENE, "given-id", record);

    assertThat(result).isInstanceOf(Result.Success.class);
    var success = (Result.Success<Countdown, ResponseDirective>) result;
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new Countdown.システムは数を減らす(2),
            new Countdown.システムは数を減らす(1),
            new Countdown.システムは数を減らす(0),
            new Countdown.システムは数え終わったことを伝える());
    assertThat(success.last().course()).isEqualTo(Course.goals);
    assertThat(success.id()).isEqualTo("given-id");
    assertThat(success.start()).isEqualTo(FROM_SCENE);
    assertThat(behavior.calls()).isEqualTo(3);
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(result);

    var expected =
        new Scenario().run("given-id", actor, new CountdownBehavior(), FROM_SCENE, Completion.NONE);
    assertSameOutcome(result, expected);
  }

  @Test
  void 長いほう_骨組みのまま入口から_NotImplementedYetで_Scenario_runと同じ() {
    var result =
        new ListConversationsSkeleton(actor).interactedBy(actor, FROM_ENTRY, "given-id", record);

    assertThat(result).isInstanceOf(Result.Failure.class);
    var reason = ((Result.Failure<ListConversations, ResponseDirective>) result).reason();
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.endpoints.basics." + ENTRY);
    assertThat(result.performed()).isEmpty();
    assertThat(result.id()).isEqualTo("given-id");
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(result);

    var expected =
        new Scenario()
            .run(
                "given-id",
                actor,
                new ListConversationsSkeleton(actor),
                FROM_ENTRY,
                Completion.NONE);
    assertSameOutcome(result, expected);
  }

  @Test
  void 長いほう_骨組みのままシーンから_NotImplementedYetで_Scenario_runと同じ() {
    Start<ListConversations> fromScene =
        Start.fromScene(new ListConversations.システムは参加している会話の一覧を取得する(ME));
    var result =
        new ListConversationsSkeleton(actor).interactedBy(actor, fromScene, "given-id", record);

    var reason = ((Result.Failure<ListConversations, ResponseDirective>) result).reason();
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.basics." + ENTRY);
    assertThat(result.performed())
        .extracting(Context::scene)
        .containsExactly(new ListConversations.システムは参加している会話の一覧を取得する(ME));
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(result);

    var expected =
        new Scenario()
            .run(
                "given-id",
                actor,
                new ListConversationsSkeleton(actor),
                fromScene,
                Completion.NONE);
    assertSameOutcome(result, expected);
  }

  // ---- 短いほう（id を作る。完了の受け口は無い）

  @Test
  void 短いほう_入口から_成功し_idが空でない() {
    var result = listing().interactedBy(actor, FROM_ENTRY);

    assertThat(result).isInstanceOf(Result.Success.class);
    var success = (Result.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.start()).isEqualTo(FROM_ENTRY);
    assertThat(success.actor()).isSameAs(actor);
    assertThat(success.id()).isNotBlank();
  }

  @Test
  void 短いほう_シーンから_成功し_idが空でない() {
    var result = new CountdownBehavior().interactedBy(actor, FROM_SCENE);

    assertThat(result).isInstanceOf(Result.Success.class);
    var success = (Result.Success<Countdown, ResponseDirective>) result;
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new Countdown.システムは数を減らす(2),
            new Countdown.システムは数を減らす(1),
            new Countdown.システムは数を減らす(0),
            new Countdown.システムは数え終わったことを伝える());
    assertThat(success.start()).isEqualTo(FROM_SCENE);
    assertThat(success.id()).isNotBlank();
  }

  @Test
  void 短いほう_2回流すと_idが違う() {
    var first = listing().interactedBy(actor, FROM_ENTRY);
    var second = listing().interactedBy(actor, FROM_ENTRY);

    assertThat(first).isInstanceOf(Result.Success.class);
    assertThat(second).isInstanceOf(Result.Success.class);
    assertThat(first.id()).isNotBlank();
    assertThat(second.id()).isNotBlank();
    assertThat(first.id()).isNotEqualTo(second.id());
  }
}
