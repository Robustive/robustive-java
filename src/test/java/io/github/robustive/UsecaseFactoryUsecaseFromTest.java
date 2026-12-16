package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.R;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * {@link Robustive.UsecaseFactory#usecaseFrom}: ユースケースが型で決まっている所で、入口から始める {@link Usecase} を、型の付いたまま作る
 */
class UsecaseFactoryUsecaseFromTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  private static ListConversationsBehavior listing() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
  }

  /** 2 つのユースケースを登録し、{@link Robustive.UsecaseFactory} を、型の付いたまま持つ（生成物の {@code R} の振り分けの形を試す） */
  private static final class Typed extends Robustive {

    final UsecaseFactory<ListConversations, ResponseDirective> listConversations =
        register("messaging", "listConversations", Scenario::new);

    final UsecaseFactory<Countdown, ResponseDirective> countdown =
        register("sample", "countdown", Scenario::new);

    /** ドメインとユースケースの名前で振り分ける。未検査のキャストを使わない */
    Optional<Usecase<?, ResponseDirective>> typedUsecaseFrom(
        String domain,
        String usecase,
        String course,
        String sceneName,
        RawValues raw,
        R.Delegates delegates) {
      return switch (domain) {
        case "messaging" ->
            switch (usecase) {
              case "listConversations" ->
                  Optional.of(
                      listConversations
                          .usecaseFrom(course, sceneName, raw)
                          .set(delegates.messaging().listConversations().get()));
              default -> Optional.empty();
            };
        case "sample" ->
            switch (usecase) {
              case "countdown" ->
                  Optional.of(
                      countdown
                          .usecaseFrom(course, sceneName, raw)
                          .set(delegates.sample().countdown().get()));
              default -> Optional.empty();
            };
        default -> Optional.empty();
      };
    }
  }

  private static R.Delegates delegates() {
    return new R.Delegates(
        new R.Delegates.Messaging(UsecaseFactoryUsecaseFromTest::listing),
        new R.Delegates.Sample(CountdownBehavior::new));
  }

  @Test
  void 型の付いた委譲をsetして_入口からゴールまで流れ_結果を型のまま読める() {
    var typed = new Typed();
    var behavior = new CountdownBehavior();

    Usecase<Countdown, ResponseDirective> usecase =
        typed
            .countdown
            .usecaseFrom("basics", "システムは数を減らす", RawValues.of(Map.of("count", 2)))
            .set(behavior);

    assertThat(usecase.startsFromEntry()).isTrue();
    assertThat(usecase.domain()).isEqualTo("sample");
    assertThat(usecase.name()).isEqualTo("countdown");
    assertThat(usecase.course()).isEqualTo("basics");
    assertThat(usecase.scene()).isEqualTo("システムは数を減らす");

    InteractResult<Countdown, ResponseDirective> result = usecase.interactedBy(actor);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    // キャスト無しで、シーンの型で読める
    List<Countdown> scenes = result.performedScenario().stream().map(Context::scene).toList();
    assertThat(scenes)
        .containsExactly(
            new Countdown.システムは数を減らす(2),
            new Countdown.システムは数を減らす(1),
            new Countdown.システムは数を減らす(0),
            new Countdown.システムは数え終わったことを伝える());
    // 入口を 1 回、次を 3 回
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void 指示を_指示の型のまま読める() {
    var typed = new Typed();

    InteractResult<Countdown, ResponseDirective> result =
        typed
            .countdown
            .usecaseFrom("basics", "システムは数を減らす", RawValues.of(Map.of("count", 13)))
            .set(new CountdownBehavior())
            .interactedBy(actor);

    ResponseDirective directive = result.performedScenario().getLast().directive();
    assertThat(directive).isEqualTo(new ResponseDirective.responseWith(409));
  }

  @Test
  void 同じ名前と生の値なら_Robustiveのusecaseからと_同じ結果() {
    var typed = new Typed();

    InteractResult<Countdown, ResponseDirective> fromFactory =
        typed
            .countdown
            .usecaseFrom("basics", "システムは数を減らす", RawValues.of(Map.of("count", 13)))
            .set(new CountdownBehavior())
            .interactedBy(actor);
    InteractResult<?, ?> fromNames =
        typed
            .usecaseFrom(
                "sample",
                "countdown",
                "basics",
                "システムは数を減らす",
                RawValues.of(Map.of("count", 13)),
                delegates())
            .orElseThrow()
            .interactedBy(actor);

    assertThat(fromFactory.getClass()).isEqualTo(fromNames.getClass());
    assertThat(fromFactory.performedScenario())
        .isEqualTo(List.copyOf(fromNames.performedScenario()))
        .hasSize(2);
  }

  @Test
  void コースかシーンの名前が無くても_作るときは投げず_流すとNoSuchScene() {
    var typed = new Typed();

    var unknownScene =
        typed.listConversations.usecaseFrom("basics", "知らない", RawValues.empty()).set(listing());
    var unknownCourse =
        typed.listConversations.usecaseFrom("知らない", ENTRY, RawValues.empty()).set(listing());

    assertThat(unknownScene.scene()).isEqualTo("知らない");
    assertThat(unknownCourse.course()).isEqualTo("知らない");
    for (var usecase : List.of(unknownScene, unknownCourse)) {
      InteractResult<ListConversations, ResponseDirective> result = usecase.interactedBy(actor);
      assertThat(result).isInstanceOf(InteractResult.Failure.class);
      assertThat(((InteractResult.Failure<ListConversations, ResponseDirective>) result).reason())
          .isInstanceOf(FailureReason.NoSuchScene.class);
      assertThat(result.performedScenario()).isEmpty();
    }
  }

  @Test
  void 型の付いた振り分けで_指示を指示の型のまま読める() {
    var typed = new Typed();

    Optional<Usecase<?, ResponseDirective>> listing =
        typed.typedUsecaseFrom(
            "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), delegates());
    // サインインしていない人は、401 の指示で止まる
    InteractResult<?, ResponseDirective> refused =
        listing.orElseThrow().interactedBy(new SampleActor.Guest());
    ResponseDirective unauthorized = refused.performedScenario().getLast().directive();
    assertThat(unauthorized).isEqualTo(new ResponseDirective.responseWith(401));

    InteractResult<?, ResponseDirective> stopped =
        typed
            .typedUsecaseFrom(
                "sample",
                "countdown",
                "basics",
                "システムは数を減らす",
                RawValues.of(Map.of("count", 13)),
                delegates())
            .orElseThrow()
            .interactedBy(actor);
    ResponseDirective conflict = stopped.performedScenario().getLast().directive();
    assertThat(conflict).isEqualTo(new ResponseDirective.responseWith(409));
  }

  @Test
  void 型の付いた振り分けで_登録に無い名前は空() {
    var typed = new Typed();

    assertThat(
            typed.typedUsecaseFrom(
                "messaging", "countdown", "basics", ENTRY, RawValues.empty(), delegates()))
        .isEmpty();
    assertThat(
            typed.typedUsecaseFrom(
                "sample", "listConversations", "basics", ENTRY, RawValues.empty(), delegates()))
        .isEmpty();
    assertThat(
            typed.typedUsecaseFrom(
                "知らない", "listConversations", "basics", ENTRY, RawValues.empty(), delegates()))
        .isEmpty();
  }
}
