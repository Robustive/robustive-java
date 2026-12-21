package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.BehaviorDelegates;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsDelegate;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.R;
import io.github.robustive.sample.RelayBehavior;
import io.github.robustive.sample.RelayDelegate;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * {@link DelegateMap}: 作ったあとは変えられない。同じ鍵を 2 回入れたら投げる。{@code get} は呼ぶたびに作り方を 1 回呼ぶ。入っていなければ投げる。
 * 入れ忘れを、一覧で確かめる
 */
class DelegateMapTest {

  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private static RelayDelegate relay() {
    return new RelayDelegate(
        who -> new RelayBehavior(new RelayBehavior.Deps((actor, scene) -> {}), who));
  }

  private static ListConversationsDelegate listing() {
    return new ListConversationsDelegate(
        who -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE), who));
  }

  @Test
  void getは_鍵のユースケースの振る舞いを_型の付いたまま返す() {
    var delegateMap = DelegateMap.builder().put(Countdown.FACTORY, CountdownBehavior::new).build();
    var usecase = Countdown.Basics.システムは数を減らす(1);

    ScenarioDelegate<Countdown, ResponseDirective> delegate = delegateMap.get(usecase);

    assertThat(delegate).isInstanceOf(CountdownBehavior.class);
    assertThat(usecase.set(delegate).interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
  }

  @Test
  void getは_呼ぶたびに作り方を1回呼び_新しい振る舞いを返す() {
    var made = new AtomicInteger();
    var delegateMap =
        DelegateMap.builder()
            .put(
                Countdown.FACTORY,
                () -> {
                  made.incrementAndGet();
                  return new CountdownBehavior();
                })
            .build();
    assertThat(made).hasValue(0);

    var first = delegateMap.get(Countdown.Basics.システムは数を減らす(1));
    assertThat(made).hasValue(1);
    var second = delegateMap.get(Countdown.Basics.システムは数を減らす(1));
    assertThat(made).hasValue(2);
    assertThat(first).isNotSameAs(second);
  }

  @Test
  void 入っていなければ_IllegalStateExceptionで_ドメインとユースケースの名前を出す() {
    var delegateMap = DelegateMap.builder().put(Countdown.FACTORY, CountdownBehavior::new).build();

    assertThatThrownBy(() -> delegateMap.get(ListConversations.Basics.ユーザは会話の一覧を開く()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("messaging.listConversations");
  }

  @Test
  void 鍵はFACTORYそのもの_同じ名前で束ねた別のものは_別の鍵() {
    var other =
        UsecaseFactory.<Countdown, ResponseDirective>of(
            "sample", "countdown", (actor, course, sceneName) -> true);
    var delegateMap = DelegateMap.builder().put(Countdown.FACTORY, CountdownBehavior::new).build();

    assertThatThrownBy(() -> delegateMap.get(other.create(new Countdown.Basics.システムは数を減らす(1))))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 同じ鍵を2回入れると_IllegalArgumentException() {
    var builder = DelegateMap.builder().put(Countdown.FACTORY, CountdownBehavior::new);

    assertThatThrownBy(() -> builder.put(Countdown.FACTORY, CountdownBehavior::new))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("sample.countdown");
  }

  @Test
  void 作ったあとに作り手へ入れても_作ったものは変わらない_変える口を持たない() {
    var builder = DelegateMap.builder().put(Countdown.FACTORY, CountdownBehavior::new);
    var built = builder.build();

    builder.put(ListConversations.FACTORY, DelegateMapTest::listing);

    assertThatThrownBy(() -> built.get(ListConversations.Basics.ユーザは会話の一覧を開く()))
        .isInstanceOf(IllegalStateException.class);
    assertThat(builder.build().get(ListConversations.Basics.ユーザは会話の一覧を開く())).isNotNull();
    // 公開のメソッドは、get と requireAll だけ（入れる口、消す口は無い）
    assertThat(
            Arrays.stream(DelegateMap.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .map(java.lang.reflect.Method::getName))
        .containsExactlyInAnyOrder("get", "requireAll");
  }

  @Test
  void nullは入れられない_作り方がnullを返すと_NullPointerException() {
    assertThatThrownBy(() -> DelegateMap.builder().put(null, CountdownBehavior::new))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> DelegateMap.builder().put(Countdown.FACTORY, null))
        .isInstanceOf(NullPointerException.class);

    var returningNull = DelegateMap.builder().put(Countdown.FACTORY, () -> null).build();
    assertThatThrownBy(() -> returningNull.get(Countdown.Basics.システムは数を減らす(1)))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("sample.countdown");
  }

  /** 生成物の形の、振る舞いの表の依存（口は、試験の偽物） */
  private static BehaviorDelegates.Deps deps() {
    return new BehaviorDelegates.Deps(
        new BehaviorDelegates.Deps.Messaging(new ListConversationsBehavior.Deps(a -> MINE)),
        new BehaviorDelegates.Deps.Sample(new RelayBehavior.Deps((actor, scene) -> {})));
  }

  @Test
  void requireAllは_全部入っていれば投げない() {
    DelegateMap.builder()
        .put(ListConversations.FACTORY, DelegateMapTest::listing)
        .put(Countdown.FACTORY, CountdownBehavior::new)
        .put(R.Sample.Relay.FACTORY, DelegateMapTest::relay)
        .build()
        .requireAll(R.FACTORIES);
  }

  @Test
  void 生成物の形の表は_試験の計器のcountdownだけが足りない() {
    // 見本の BehaviorDelegates は、雛形の形の Delegate と Behavior を持つユースケースだけを載せる（計器の countdown は載らない）
    assertThatThrownBy(() -> BehaviorDelegates.of(deps()).requireAll(R.FACTORIES))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("sample.countdown")
        .hasMessageNotContaining("messaging.listConversations")
        .hasMessageNotContaining("sample.relay");
  }

  @Test
  void requireAllは_入っていないものを全部挙げて_IllegalStateException() {
    var partial = DelegateMap.builder().put(Countdown.FACTORY, CountdownBehavior::new).build();

    assertThatThrownBy(() -> partial.requireAll(R.FACTORIES))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("messaging.listConversations")
        .hasMessageContaining("sample.relay")
        .hasMessageNotContaining("sample.countdown");
  }

  @Test
  void 生成物の形の_依存を受ける口で作ると_載せたユースケースを引ける() {
    var delegateMap = BehaviorDelegates.of(deps());

    assertThat(delegateMap.get(ListConversations.Basics.ユーザは会話の一覧を開く()))
        .isInstanceOf(ListConversationsDelegate.class);
    assertThat(delegateMap.get(R.Sample.Relay.Basics.システムは値を確かめる(1)))
        .isInstanceOf(RelayDelegate.class);
    // 呼ぶたびに、新しい振る舞いをつなぐクラス
    assertThat(delegateMap.get(R.Sample.Relay.Basics.システムは値を確かめる(1)))
        .isNotSameAs(delegateMap.get(R.Sample.Relay.Basics.システムは値を確かめる(1)));
    // 依存は、振る舞いに渡る（流すと、偽物の口の答えが、ゴールに入る）
    var usecase = ListConversations.Basics.システムは参加している会話の一覧を取得する(ME);
    var result = usecase.set(delegateMap.get(usecase)).interactedBy(new SampleActor.SignedIn(ME));
    assertThat(((InteractResult.Success<?, ?>) result).lastSceneContext().scene())
        .isEqualTo(new ListConversations.Goals.システムは会話の一覧を表示する(MINE));
  }
}
