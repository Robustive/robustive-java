package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsDelegate;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * {@link UsecaseFactory}: 名前と権限の関数を束ね、シーンの値から（{@link UsecaseFactory#create}）と、外から来た名前と生の値から（{@link
 * UsecaseFactory#usecaseFrom}）、型の付いた {@link Usecase} を作る
 */
class UsecaseFactoryTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final Authorizer ANYONE = (actor, course, sceneName) -> true;

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  private static ListConversationsDelegate listing() {
    return new ListConversationsDelegate(
        who -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE), who));
  }

  @Test
  void 名前を持つ() {
    assertThat(ListConversations.FACTORY.domain()).isEqualTo("messaging");
    assertThat(ListConversations.FACTORY.usecase()).isEqualTo("listConversations");
    assertThat(ListConversations.FACTORY).hasToString("messaging.listConversations");
  }

  @Test
  void createは_シーンの値から始めるUsecaseを作る_呼ぶたびに新しい() {
    var scene = new Countdown.Basics.システムは数を減らす(1);

    var first = Countdown.FACTORY.create(scene);
    var second = Countdown.FACTORY.create(scene);

    assertThat(first).isNotSameAs(second);
    assertThat(first.id()).isNotEqualTo(second.id());
    assertThat(first.startsFromEntry()).isFalse();
    assertThat(first.course()).isEqualTo("basics");
    assertThat(first.scene()).isEqualTo("システムは数を減らす");
    assertThat(first.currentContext()).isEqualTo(Context.just(scene));
    assertThatThrownBy(() -> Countdown.FACTORY.create(null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void シーンと同じ名前のstaticなメソッドは_createと同じものを作る() {
    var made = Countdown.Basics.システムは数を減らす(3);

    assertThat(made.domain()).isEqualTo("sample");
    assertThat(made.name()).isEqualTo("countdown");
    assertThat(made.currentContext()).isEqualTo(Context.just(new Countdown.Basics.システムは数を減らす(3)));
  }

  @Test
  void 型の付いた委譲をsetして_入口からゴールまで流れ_結果を型のまま読める() {
    var behavior = new CountdownBehavior();

    Usecase<Countdown, ResponseDirective> usecase =
        Countdown.FACTORY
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
            new Countdown.Basics.システムは数を減らす(2),
            new Countdown.Basics.システムは数を減らす(1),
            new Countdown.Basics.システムは数を減らす(0),
            new Countdown.Goals.システムは数え終わったことを伝える());
    // 入口を 1 回、次を 3 回
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void 指示を_指示の型のまま読める() {
    InteractResult<Countdown, ResponseDirective> result =
        Countdown.FACTORY
            .usecaseFrom("basics", "システムは数を減らす", RawValues.of(Map.of("count", 13)))
            .set(new CountdownBehavior())
            .interactedBy(actor);

    ResponseDirective directive = result.performedScenario().getLast().directive();
    assertThat(directive).isEqualTo(new ResponseDirective.responseWith(409));
  }

  @Test
  void コースかシーンの名前が無くても_作るときは投げず_流すと_名前が無ければNoSuchScene_コースだけ違えば表が断る() {
    var unknownScene =
        ListConversations.FACTORY.usecaseFrom("basics", "知らない", RawValues.empty()).set(listing());
    var unknownCourse =
        ListConversations.FACTORY.usecaseFrom("知らない", ENTRY, RawValues.empty()).set(listing());

    assertThat(unknownScene.scene()).isEqualTo("知らない");
    assertThat(unknownCourse.course()).isEqualTo("知らない");

    InteractResult<ListConversations, ResponseDirective> noScene = unknownScene.interactedBy(actor);
    assertThat(((InteractResult.Failure<ListConversations, ResponseDirective>) noScene).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(noScene.performedScenario()).isEmpty();

    // 委譲は、シーンの名前だけで入口を引く（D-52）。権限の表が、コースと名前の組で断る
    InteractResult<ListConversations, ResponseDirective> otherCourse =
        unknownCourse.interactedBy(actor);
    assertThat(
            ((InteractResult.Failure<ListConversations, ResponseDirective>) otherCourse).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(otherCourse.performedScenario())
        .extracting(context -> context.scene())
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
  }

  @Test
  void 入口から作るとき_コースとシーンと生の値がnullなら_NullPointerException() {
    var factory = ListConversations.FACTORY;

    assertThatThrownBy(() -> factory.usecaseFrom(null, ENTRY, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> factory.usecaseFrom("basics", null, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> factory.usecaseFrom("basics", ENTRY, null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void 空の名前は_束ねられない() {
    assertThatThrownBy(() -> UsecaseFactory.of("", "b", ANYONE))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> UsecaseFactory.of("a", "", ANYONE))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void nullは_束ねられない() {
    assertThatThrownBy(() -> UsecaseFactory.of(null, "b", ANYONE))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("domain");
    assertThatThrownBy(() -> UsecaseFactory.of("a", null, ANYONE))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("usecase");
    assertThatThrownBy(() -> UsecaseFactory.of("a", "b", null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("authorizer");
  }

  @Test
  void 同じ名前でも_束ねるだけなら投げない_二重は一覧を作るときに見る() {
    var first = UsecaseFactory.<Countdown, ResponseDirective>of("a", "b", ANYONE);
    var second = UsecaseFactory.<Countdown, ResponseDirective>of("a", "b", ANYONE);

    assertThat(first).isNotSameAs(second);
    assertThatThrownBy(() -> UsecaseFactoryMap.of(first, second))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("a.b");
  }
}
