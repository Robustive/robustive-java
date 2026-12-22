package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ActorKind;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsDelegate;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.R;
import io.github.robustive.sample.RelayBehavior;
import io.github.robustive.sample.RelayUsecase.Relay;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * {@link Usecase#interactedBy} の流れ（入口、権限、権限が無いときの行き先、ゴールまで、失敗の種類、上限、時刻、{@link
 * ScenarioDelegate#complete}）
 */
class UsecaseTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  /** {@link ScenarioDelegate#complete} が受けた結果（受けた順） */
  private final List<InteractResult<?, ?>> completed = new CopyOnWriteArrayList<>();

  /** complete を記録する包み */
  private <S extends Scenes, D> ScenarioDelegate<S, D> rec(ScenarioDelegate<S, D> inner) {
    return new ScenarioDelegateWrapper<>(inner) {
      @Override
      public void complete(InteractResult<S, D> result) {
        completed.add(result);
        super.complete(result);
      }
    };
  }

  private static ListConversationsDelegate listing(ListConversationsBehavior.ConversationQuery q) {
    return new ListConversationsDelegate(
        who -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(q), who));
  }

  private static Usecase<ListConversations, ResponseDirective> listingEntry(
      String course, String scene) {
    return ListConversations.FACTORY.usecaseFrom(course, scene, RawValues.empty());
  }

  /** 値を確かめて返す（入口は、値の形が悪ければ、ゴールを返す）。確かめたシーンを audited に記録する */
  private static RelayBehavior relay(List<Relay> audited) {
    return new RelayBehavior(new RelayBehavior.Deps((actor, scene) -> audited.add(scene)));
  }

  /** 値を確かめて返すの入口に、整数でない値を送る */
  private static Usecase<Relay, ResponseDirective> relayEntryWithBadValue() {
    return Relay.FACTORY.usecaseFrom(
        "basics", "システムは値を確かめる", RawValues.of(Map.of("value", "整数でない")));
  }

  private static Usecase<Countdown, ResponseDirective> countdownEntry(long count) {
    return Countdown.FACTORY.usecaseFrom(
        "basics", "システムは数を減らす", RawValues.of(Map.of("count", count)));
  }

  /** 入口から、書いてある振る舞いで流す */
  private InteractResult<ListConversations, ResponseDirective> runEntry(
      Actor actor, ListConversationsBehavior.ConversationQuery query, String course, String scene) {
    return listingEntry(course, scene).set(rec(listing(query))).interactedBy(actor);
  }

  private static FailureReason reasonOf(InteractResult<?, ?> result) {
    assertThat(result).isInstanceOf(InteractResult.Failure.class);
    return ((InteractResult.Failure<?, ?>) result).reason();
  }

  /** 上限を変えて流し、終わりに戻す */
  static void withStepLimit(int stepLimit, Runnable run) {
    int before = Robustive.stepLimit();
    Robustive.setStepLimit(stepLimit);
    try {
      run.run();
    } finally {
      Robustive.setStepLimit(before);
    }
  }

  // ---- 成功

  @Test
  void Rの形_シーンから_ゴールまで流れる() {
    var actor = new SampleActor.SignedIn(ME);
    Usecase<ListConversations, ResponseDirective> usecase =
        R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();

    InteractResult<ListConversations, ResponseDirective> result =
        usecase.set(listing(accountId -> MINE)).interactedBy(actor);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    var success = (InteractResult.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する(),
            new ListConversations.Goals.システムは会話の一覧を表示する(MINE));
    assertThat(success.lastSceneContext())
        .isEqualTo(Context.just(new ListConversations.Goals.システムは会話の一覧を表示する(MINE)));
    assertThat(success.lastSceneContext().course()).isEqualTo(Course.goals);
    assertThat(success.id()).isEqualTo(usecase.id());
    assertThat(success.domain()).isEqualTo("messaging");
    assertThat(success.usecase()).isEqualTo("listConversations");
    assertThat(success.actor()).isSameAs(actor);
    assertThat(success.elapsed().isNegative()).isFalse();
    assertThat(success.endAt()).isAfterOrEqualTo(success.startAt());
  }

  @Test
  void Rからたどった型と_入れ物からたどった型は_同じ1つの型() {
    assertThat(R.Messaging.ListConversations.class).isSameAs(ListConversations.class);
    assertThat(R.Messaging.ListConversations.FACTORY).isSameAs(ListConversations.FACTORY);
    // new あり: シーンの値。new なし: 流すもの
    Object scene = new R.Messaging.ListConversations.Basics.ユーザは会話の一覧を開く();
    Object usecase = R.Messaging.ListConversations.Basics.ユーザは会話の一覧を開く();
    assertThat(scene).isInstanceOf(ListConversations.Basics.class);
    assertThat(usecase).isInstanceOf(Usecase.class);
  }

  @Test
  void 入口から_ゴールまで流れる() {
    var actor = new SampleActor.SignedIn(ME);
    var result =
        runEntry(
            actor,
            accountId -> {
              assertThat(accountId).isEqualTo(ME);
              return MINE;
            },
            "basics",
            ENTRY);

    var success = (InteractResult.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.Basics.システムは参加している会話の一覧を取得する(),
            new ListConversations.Goals.システムは会話の一覧を表示する(MINE));
    assertThat(success.actor()).isSameAs(actor);
  }

  @Test
  void basicsのシーンから_ゴールまで流れる() {
    var behavior = new CountdownBehavior();

    var result =
        Countdown.Basics.システムは数を減らす(3).set(behavior).interactedBy(new SampleActor.SignedIn(ME));

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new Countdown.Basics.システムは数を減らす(3),
            new Countdown.Basics.システムは数を減らす(2),
            new Countdown.Basics.システムは数を減らす(1),
            new Countdown.Basics.システムは数を減らす(0),
            new Countdown.Goals.システムは数え終わったことを伝える());
    assertThat(success.performedScenario())
        .extracting(Context::course)
        .last()
        .isEqualTo(Course.goals);
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void 指示のあるコンテキストで_ゴールでなくても止まる() {
    var behavior = new CountdownBehavior();
    var result = countdownEntry(15).set(behavior).interactedBy(new SampleActor.SignedIn(ME));

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.lastSceneContext().scene())
        .isEqualTo(new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(13));
    assertThat(success.lastSceneContext().course()).isEqualTo(Course.alternatives);
    assertThat(success.lastSceneContext().directive())
        .isEqualTo(new ResponseDirective.responseWith(409));
    // 入口 1 回と、15 → 14、14 → 13、13 → 止める、の 3 回。止まったあとは、呼ばない
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void ゴールのシーンから始めると_振る舞いを呼ばずに成功する() {
    var behavior = new CountdownBehavior();
    // 雛形の表は、goals から始めることを許せない（並びは basics と alternatives だけ）ので、だれでも通す表で作る
    var result =
        countdownWith(ANYONE)
            .create(new Countdown.Goals.システムは数え終わったことを伝える())
            .set(behavior)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario()).hasSize(1);
    assertThat(behavior.calls()).isZero();
  }

  @Test
  void 終わったUsecaseをもう1回流すと_IllegalStateExceptionで_振る舞いもcompleteも包む口も呼ばない() {
    var behavior = new CountdownBehavior();
    var usecase = Countdown.Basics.システムは数を減らす(2).set(rec(behavior));
    var actor = new SampleActor.SignedIn(ME);
    var wrapped = new AtomicInteger();

    var first = usecase.interactedBy(actor);

    assertThat(first.performedScenario()).hasSize(4);
    assertThatThrownBy(() -> usecase.interactedBy(actor))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("終わった");
    assertThatThrownBy(() ->
            usecase.interactedBy(
                actor,
                recursive -> {
                  wrapped.incrementAndGet();
                  return recursive.get();
                }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(behavior.calls()).isEqualTo(3);
    assertThat(wrapped).hasValue(0);
    assertThat(completed).containsExactly(first);
  }

  @Test
  void 終わったUsecaseをinteractedByAsyncで流すと_CompletableFutureがIllegalStateExceptionで終わる() {
    var usecase = Countdown.Basics.システムは数を減らす(0).set(rec(new CountdownBehavior()));
    usecase.interactedBy(new SampleActor.SignedIn(ME));

    var future = usecase.interactedByAsync(new SampleActor.SignedIn(ME));

    assertThatThrownBy(() -> future.get(10, java.util.concurrent.TimeUnit.SECONDS))
        .isInstanceOf(java.util.concurrent.ExecutionException.class)
        .cause()
        .isInstanceOf(IllegalStateException.class);
    assertThat(completed).hasSize(1);
  }

  @Test
  void 権限で断られた行き先で終わったものも_入口が終わりのシーンを返したものも_もう流せない() {
    var refused =
        countdownFrom((actor, course, sceneName) -> false, new Countdown.Basics.システムは数を減らす(1))
            .set(
                new ScenarioDelegateWrapper<>(new CountdownBehavior()) {
                  @Override
                  public Context<Countdown, ResponseDirective> unauthorized(
                      Actor actor, String course, String sceneName) {
                    return COUNTED;
                  }
                });
    refused.interactedBy(new SampleActor.Nobody());
    assertThatThrownBy(() -> refused.interactedBy(new SampleActor.Nobody()))
        .isInstanceOf(IllegalStateException.class);

    var badValue = relayEntryWithBadValue().set(relay(new ArrayList<>()));
    badValue.interactedBy(new SampleActor.Nobody());
    assertThatThrownBy(() -> badValue.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 作ったばかりの_終わりのシーンから始めるUsecaseは_まだ流していないので流せる() {
    // 雛形の表は、goals から始めることを許せないので、だれでも通す表で作る
    var usecase =
        countdownWith(ANYONE)
            .create(new Countdown.Goals.システムは数え終わったことを伝える())
            .set(rec(new CountdownBehavior()));

    assertThat(usecase.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThatThrownBy(() -> usecase.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 途中で失敗したUsecaseは_着いた所から続けられる() {
    var fail = new java.util.concurrent.atomic.AtomicBoolean(true);
    var behavior = new CountdownBehavior();
    var usecase =
        Countdown.Basics.システムは数を減らす(2)
            .set(
                rec((to, actor) -> {
                  if (to.scene() instanceof Countdown.Basics.システムは数を減らす(long count)
                      && count == 1
                      && fail.getAndSet(false)) {
                    throw new IOException("いちど失敗");
                  }
                  return behavior.next(to, actor);
                }));

    var first = usecase.interactedBy(new SampleActor.SignedIn(ME));
    var second = usecase.interactedBy(new SampleActor.SignedIn(ME));

    assertThat(reasonOf(first)).isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(second).isInstanceOf(InteractResult.Success.class);
    assertThat(second.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new Countdown.Basics.システムは数を減らす(1),
            new Countdown.Basics.システムは数を減らす(0),
            new Countdown.Goals.システムは数え終わったことを伝える());
    assertThat(completed).containsExactly(first, second);
  }

  // ---- 失敗

  @Test
  void 入口が_形の悪い値にゴールを返すと_権限を確かめずにそこで終える() {
    List<Relay> audited = new ArrayList<>();
    var result =
        relayEntryWithBadValue().set(rec(relay(audited))).interactedBy(new SampleActor.Nobody());

    var success = (InteractResult.Success<Relay, ResponseDirective>) result;
    // 表はだれでもない人を断るが、入口が終わりのシーンを返したので、表を通らずに終える。権限で断った印は付かない
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario())
        .containsExactly(
            Context.withDirective(
                new Relay.Goals.値が整数でない場合_システムは値の誤りを伝える(),
                new ResponseDirective.responseWith(400)));
    assertThat(audited).isEmpty();
  }

  @Test
  void 権限が無いと_入口のあと_次の振る舞いを呼ばずに断る() {
    var called = new AtomicInteger();
    var result =
        runEntry(
            new SampleActor.Guest(ME),
            accountId -> {
              called.incrementAndGet();
              return MINE;
            },
            "basics",
            ENTRY);

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    // 入口は、権限の確かめより先に呼ばれ、来た値の形だけを見て、始めのシーンを作る。並びは、その 1 つ
    var started =
        Context.<ListConversations, ResponseDirective>just(
            new ListConversations.Basics.システムは参加している会話の一覧を取得する());
    assertThat(result.performedScenario()).containsExactly(started);
    assertThat(
            ((InteractResult.Failure<ListConversations, ResponseDirective>) result)
                .failedSceneContext())
        .contains(started);
    assertThat(called).hasValue(0);
  }

  @Test
  void 権限が無いと_シーンから始めても_振る舞いを呼ばない() {
    var called = new AtomicInteger();
    var result =
        ListConversations.Basics.システムは参加している会話の一覧を取得する()
            .set(
                listing(accountId -> {
                  called.incrementAndGet();
                  return MINE;
                }))
            .interactedBy(new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
    assertThat(called).hasValue(0);
  }

  @Test
  void 委譲の権限が断ると_入口は呼ぶが_次の振る舞いは呼ばない() {
    var behavior = new CountdownBehavior();
    var refusing =
        new ScenarioDelegateWrapper<Countdown, ResponseDirective>(behavior) {
          @Override
          public boolean authorize(
              Actor actor, String domain, String usecase, String course, String sceneName) {
            return false;
          }
        };

    var result = countdownEntry(1).set(refusing).interactedBy(new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new Countdown.Basics.システムは数を減らす(1));
    // 入口の 1 回だけ
    assertThat(behavior.calls()).isEqualTo(1);
  }

  @Test
  void 委譲の権限は_ドメインとユースケースの名前を受ける() {
    List<String> asked = new ArrayList<>();
    var result =
        Countdown.Basics.システムは数を減らす(0)
            .set(
                new ScenarioDelegate<>() {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to, Actor actor) {
                    return Context.just(new Countdown.Goals.システムは数え終わったことを伝える());
                  }

                  @Override
                  public boolean authorize(
                      Actor actor, String domain, String usecase, String course, String sceneName) {
                    asked.add(domain + "." + usecase + "." + course + "." + sceneName);
                    return true;
                  }
                })
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(asked).containsExactly("sample.countdown.basics.システムは数を減らす");
  }

  @Test
  void 無い入口は_シーンが無い() {
    var result = runEntry(new SampleActor.SignedIn(ME), accountId -> MINE, "basics", "無い");

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(((FailureReason.NoSuchScene) reason).error().where())
        .isEqualTo("messaging.listConversations.endpoints.basics.無い");
    assertThat(result.performedScenario()).isEmpty();
  }

  @Test
  void ゴールの道は_シーンが無い() {
    var result =
        runEntry(new SampleActor.SignedIn(ME), accountId -> MINE, "goals", "システムは会話の一覧を表示する");

    assertThat(reasonOf(result)).isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void フロントのシーンを入口に指すと_シーンが無い() {
    var result =
        runEntry(new SampleActor.SignedIn(ME), accountId -> MINE, "basics", "ユーザは会話の一覧を開く");

    assertThat(reasonOf(result)).isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 入口のコースが違っても_名前が合えば入口は呼ばれ_表がコースと名前の組で断る() {
    var called = new AtomicInteger();
    var result =
        runEntry(
            new SampleActor.SignedIn(ME),
            accountId -> {
              called.incrementAndGet();
              return MINE;
            },
            "alternatives",
            ENTRY);

    // 委譲は、シーンの名前だけで入口を引く（D-52。コースは見ない）。権限の表は、コースと名前の組で引くので、断る
    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
    assertThat(called).hasValue(0);
  }

  @Test
  void 委譲の入口の既定は_どの名前もシーンが無い_場所は流れているUsecaseから作る() {
    var result =
        countdownEntry(1)
            .set((to, actor) -> Context.just(new Countdown.Goals.システムは数え終わったことを伝える()))
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(((FailureReason.NoSuchScene) reason).error().where())
        .isEqualTo("sample.countdown.endpoints.basics.システムは数を減らす");
  }

  @Test
  void 委譲の入口の既定を_流れの外で呼ぶと_IllegalStateException() {
    ScenarioDelegate<Countdown, ResponseDirective> delegate =
        (to, actor) -> Context.just(new Countdown.Goals.システムは数え終わったことを伝える());

    assertThatThrownBy(() ->
            delegate.validateEntry(new SampleActor.SignedIn(ME), "basics", "x", RawValues.empty()))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void フロントのシーンに着くと_ここでは動かない() {
    var result =
        ListConversations.Basics.ユーザは会話の一覧を開く()
            .set(listing(accountId -> MINE))
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotRunHere.class);
    assertThat(((FailureReason.NotRunHere) reason).error().where())
        .isEqualTo("messaging.listConversations.basics.ユーザは会話の一覧を開く");
    var failure = (InteractResult.Failure<ListConversations, ResponseDirective>) result;
    assertThat(failure.failedSceneContext())
        .contains(Context.just(new ListConversations.Basics.ユーザは会話の一覧を開く()));
  }

  @Test
  void 骨組みのまま入口から_まだ書いていない() {
    var result =
        listingEntry("basics", ENTRY).set(skeleton()).interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.endpoints.basics." + ENTRY);
    assertThat(result.performedScenario()).isEmpty();
  }

  @Test
  void 骨組みのままシーンから_まだ書いていない() {
    var result =
        ListConversations.Basics.システムは参加している会話の一覧を取得する()
            .set(skeleton())
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.basics." + ENTRY);
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
  }

  @Test
  void 振る舞いが投げた検査される例外は_そのまま失敗に持つ() {
    var thrown = new IOException("つなげない");
    var result =
        runEntry(
            new SampleActor.SignedIn(ME),
            accountId -> {
              throw thrown;
            },
            "basics",
            ENTRY);

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(((FailureReason.BehaviorThrew) reason).error()).isSameAs(thrown);
    var failure = (InteractResult.Failure<ListConversations, ResponseDirective>) result;
    assertThat(failure.failedSceneContext())
        .contains(Context.just(new ListConversations.Basics.システムは参加している会話の一覧を取得する()));
  }

  @Test
  void 振る舞いが投げた実行時の例外も_そのまま失敗に持つ() {
    var thrown = new IllegalStateException("壊れた");
    var result =
        runEntry(
            new SampleActor.SignedIn(ME),
            accountId -> {
              throw thrown;
            },
            "basics",
            ENTRY);

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.BehaviorThrew(thrown));
  }

  @Test
  void 割り込まれたら_失敗にして_割り込みの印を立て直す() {
    var thrown = new InterruptedException();
    try {
      var result =
          runEntry(
              new SampleActor.SignedIn(ME),
              accountId -> {
                throw thrown;
              },
              "basics",
              ENTRY);

      assertThat(reasonOf(result)).isEqualTo(new FailureReason.BehaviorThrew(thrown));
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }

  @Test
  void 振る舞いがnullを返すと_失敗になる() {
    var result =
        Countdown.Basics.システムは数を減らす(1)
            .set((to, actor) -> null)
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(((FailureReason.BehaviorThrew) reason).error())
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("sample.countdown.basics.システムは数を減らす");
  }

  @Test
  void 入口がnullを返すと_失敗になる() {
    var result =
        countdownEntry(1)
            .set(
                new ScenarioDelegate<>() {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to, Actor actor) {
                    throw new AssertionError("呼ばれない");
                  }

                  @Override
                  public Context<Countdown, ResponseDirective> validateEntry(
                      Actor actor, String course, String sceneName, RawValues raw) {
                    return null;
                  }
                })
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(((FailureReason.BehaviorThrew) reasonOf(result)).error())
        .isInstanceOf(NullPointerException.class);
  }

  // ---- 権限（Authorizer と委譲の authorize の AND、入口との順、権限が無いときの行き先）

  /** 呼ばれた順（入口、表、委譲の権限、行き先、次、complete）を書き留める */
  private final List<String> calls = new CopyOnWriteArrayList<>();

  /** 書き留める表。受けた名前を {@code calls} に書き、決めた答えを返す */
  private Authorizer table(boolean answer) {
    return (actor, course, sceneName) -> {
      calls.add("canAuthorize " + course + "/" + sceneName);
      return answer;
    };
  }

  /**
   * 書き留める、数を数える委譲。入口と次は、見本の {@link CountdownBehavior} に回す。委譲の権限と、行き先と、入口の返り値は、試験ごとに決める。
   * complete は、{@code calls} と {@code completed} に書く
   */
  private final class Probe extends ScenarioDelegateWrapper<Countdown, ResponseDirective> {
    boolean authorizeReturns = true;
    Context<Countdown, ResponseDirective> unauthorizedReturns;
    Exception throwsFromUnauthorized;

    /** {@code null} でなければ、入口は、見本に回さずに、これを返す */
    Context<Countdown, ResponseDirective> entryReturns;

    Exception throwsFromEntry;

    /** 入口が受けたアクター（受けた順） */
    final List<Actor> entryActors = new ArrayList<>();

    Probe() {
      super(new CountdownBehavior());
    }

    @Override
    public Context<Countdown, ResponseDirective> next(
        Context<Countdown, ResponseDirective> to, Actor actor) throws Exception {
      calls.add("next");
      return super.next(to, actor);
    }

    @Override
    public Context<Countdown, ResponseDirective> validateEntry(
        Actor actor, String course, String sceneName, RawValues raw) throws Exception {
      calls.add("entry");
      entryActors.add(actor);
      if (throwsFromEntry != null) {
        throw throwsFromEntry;
      }
      return entryReturns != null
          ? entryReturns
          : super.validateEntry(actor, course, sceneName, raw);
    }

    @Override
    public boolean authorize(
        Actor actor, String domain, String usecase, String course, String sceneName) {
      calls.add("authorize " + domain + "." + usecase + "." + course + "/" + sceneName);
      return authorizeReturns;
    }

    @Override
    public Context<Countdown, ResponseDirective> unauthorized(
        Actor actor, String course, String sceneName) throws Exception {
      calls.add("unauthorized " + course + "/" + sceneName);
      if (throwsFromUnauthorized != null) {
        throw throwsFromUnauthorized;
      }
      return unauthorizedReturns;
    }

    @Override
    public void complete(InteractResult<Countdown, ResponseDirective> result) {
      calls.add("complete");
      completed.add(result);
    }
  }

  private static final String COUNT = "システムは数を減らす";
  private static final Context<Countdown, ResponseDirective> COUNTED =
      Context.just(new Countdown.Goals.システムは数え終わったことを伝える());

  /** だれでも、どのシーンからでも通す表 */
  private static final Authorizer ANYONE = (actor, course, sceneName) -> true;

  /** 表を変えた、数を数えるユースケース */
  private static UsecaseFactory<Countdown, ResponseDirective> countdownWith(Authorizer table) {
    return UsecaseFactory.of("sample", "countdown", table);
  }

  /** 表を変えて、入口から、数を数える */
  private static Usecase<Countdown, ResponseDirective> countdownEntry(
      Authorizer table, long count) {
    return countdownWith(table).usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", count)));
  }

  /** 表を変えて、シーンから、数を数える */
  private static Usecase<Countdown, ResponseDirective> countdownFrom(
      Authorizer table, Countdown scene) {
    return countdownWith(table).create(scene);
  }

  @Test
  void 表が断ると_委譲の権限を呼ばずに断る() {
    var probe = new Probe();

    var result = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(calls)
        .containsExactly(
            "entry", "canAuthorize basics/" + COUNT, "unauthorized basics/" + COUNT, "complete");
  }

  @Test
  void 表が通しても_委譲の権限が断れば断る_委譲は表の拒否を覆せない() {
    var probe = new Probe();
    probe.authorizeReturns = false;

    var result = runOnce(countdownEntry(table(true), 2).set(probe), new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(calls)
        .containsExactly(
            "entry",
            "canAuthorize basics/" + COUNT,
            "authorize sample.countdown.basics/" + COUNT,
            "unauthorized basics/" + COUNT,
            "complete");

    // 委譲が true でも、表が false なら断る
    calls.clear();
    probe.authorizeReturns = true;
    var refused = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.SignedIn(ME));
    assertThat(reasonOf(refused)).isEqualTo(new FailureReason.NotAuthorized());
  }

  @Test
  void 表と委譲の権限が通れば_行き先を呼ばずに流れ_ふつうの成功の印はfalse() {
    var probe = new Probe();

    var result = runOnce(countdownEntry(table(true), 1).set(probe), new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isFalse();
    assertThat(calls)
        .containsExactly(
            "entry",
            "canAuthorize basics/" + COUNT,
            "authorize sample.countdown.basics/" + COUNT,
            "next",
            "next",
            "complete");
  }

  @Test
  void 入口から始めると_表と委譲の権限には_外から来た名前が渡る_入口が返したシーンの名前ではない() {
    var probe = new Probe();
    // 入口が、コースも名前も違う、終わりでないシーンを返す
    probe.entryReturns = Context.just(new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(1));
    probe.authorizeReturns = false;
    probe.unauthorizedReturns = COUNTED;

    var result = runOnce(countdownEntry(table(true), 1).set(probe), new SampleActor.SignedIn(ME));

    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
    assertThat(calls)
        .containsExactly(
            "entry",
            "canAuthorize basics/" + COUNT,
            "authorize sample.countdown.basics/" + COUNT,
            "unauthorized basics/" + COUNT,
            "complete");
  }

  @Test
  void 入口がゴールを返すと_権限を確かめずに_ふつうの成功で終える_権限の無いアクターでも() {
    var probe = new Probe();
    probe.entryReturns = COUNTED;
    probe.unauthorizedReturns = COUNTED;

    var result = runOnce(countdownEntry(table(false), 1).set(probe), new SampleActor.Nobody());

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario()).containsExactly(COUNTED);
    assertThat(calls).containsExactly("entry", "complete");
  }

  @Test
  void 入口が指示つきのシーンを返すと_ゴールでなくても_権限を確かめずに_ふつうの成功で終える() {
    var probe = new Probe();
    var stopped =
        Context.<Countdown, ResponseDirective>withDirective(
            new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(13),
            new ResponseDirective.responseWith(409));
    probe.entryReturns = stopped;
    probe.authorizeReturns = false;
    probe.unauthorizedReturns = COUNTED;

    var result = runOnce(countdownEntry(table(false), 13).set(probe), new SampleActor.Nobody());

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario()).containsExactly(stopped);
    assertThat(calls).containsExactly("entry", "complete");
  }

  @Test
  void シーンから始めると_始めのシーンがゴールでも_権限を確かめる() {
    var probe = new Probe();

    var result =
        runOnce(
            countdownFrom(table(false), new Countdown.Goals.システムは数え終わったことを伝える()).set(probe),
            new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(calls)
        .containsExactly(
            "canAuthorize goals/システムは数え終わったことを伝える",
            "unauthorized goals/システムは数え終わったことを伝える",
            "complete");
  }

  @Test
  void 入口には_流したアクターが_そのまま渡る() {
    var guest = new SampleActor.Guest(ME);
    var probe = new Probe();

    runOnce(countdownEntry(table(true), 0).set(probe), guest);
    runOnce(
        countdownEntry(table(true), 0).set(new ScenarioDelegateWrapper<>(probe) {}),
        new SampleActor.Nobody());

    assertThat(probe.entryActors).hasSize(2);
    assertThat(probe.entryActors.get(0)).isSameAs(guest);
    assertThat(probe.entryActors.get(1)).isInstanceOf(SampleActor.Nobody.class);
    // Actor#kind は、狭めた型で読める
    ActorKind kind = guest.kind();
    assertThat(kind).isEqualTo(ActorKind.guest);
  }

  @Test
  void 入口のメソッドは_最初にアクターを受ける() {
    for (Class<?> type : List.of(ScenarioDelegate.class, ScenarioDelegateWrapper.class)) {
      var validateEntries =
          Arrays.stream(type.getDeclaredMethods())
              .filter(method -> method.getName().equals("validateEntry"))
              .toList();
      assertThat(validateEntries).as(type.getSimpleName()).hasSize(1);
      assertThat(validateEntries.getFirst().getParameterTypes())
          .as(type.getSimpleName())
          .containsExactly(Actor.class, String.class, String.class, RawValues.class);
      // 前の名前（アクターを受けた entry）は、残っていない
      assertThat(type.getDeclaredMethods())
          .extracting(java.lang.reflect.Method::getName)
          .as(type.getSimpleName())
          .doesNotContain("entry");
    }
  }

  @Test
  void 振る舞いのメソッドは_scenarioを受けない_Scenarioは公開の型でない() throws Exception {
    assertThat(ScenarioDelegate.class.getMethod("next", Context.class, Actor.class)).isNotNull();
    assertThat(
            ScenarioDelegate.class.getMethod(
                "unauthorized", Actor.class, String.class, String.class))
        .isNotNull();
    for (var method : ScenarioDelegate.class.getMethods()) {
      assertThat(method.getParameterTypes())
          .as(method.getName())
          .allSatisfy(type -> assertThat(type.getSimpleName()).isNotEqualTo("Scenario"));
    }
    assertThatThrownBy(() -> Class.forName("io.github.robustive.Scenario"))
        .isInstanceOf(ClassNotFoundException.class);
    assertThatThrownBy(() -> Class.forName("io.github.robustive.ScenarioFactory"))
        .isInstanceOf(ClassNotFoundException.class);
  }

  @Test
  void シーンから始めると_表と委譲の権限と行き先には_そのシーンのコースと名前が渡る() {
    var probe = new Probe();
    probe.authorizeReturns = false;

    runOnce(
        countdownFrom(table(true), new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(13)).set(probe),
        new SampleActor.SignedIn(ME));

    assertThat(calls)
        .containsExactly(
            "canAuthorize alternatives/不吉な数の場合_システムは数えるのをやめる",
            "authorize sample.countdown.alternatives/不吉な数の場合_システムは数えるのをやめる",
            "unauthorized alternatives/不吉な数の場合_システムは数えるのをやめる",
            "complete");
  }

  @Test
  void 入口が失敗すると_表も委譲の権限も呼ばずに_その失敗を返す_権限の無いアクターでも() {
    var nobody = new SampleActor.Nobody();

    // 知らない名前
    var probe = new Probe();
    var unknown =
        runOnce(
            countdownWith(table(false)).usecaseFrom("basics", "無い", RawValues.empty()).set(probe),
            nobody);
    assertThat(reasonOf(unknown)).isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(unknown.performedScenario()).isEmpty();

    // 投げた
    var thrown = new IOException("読めない");
    probe.throwsFromEntry = thrown;
    var threw = runOnce(countdownEntry(table(false), 1).set(probe), nobody);
    assertThat(reasonOf(threw)).isEqualTo(new FailureReason.BehaviorThrew(thrown));
    assertThat(threw.performedScenario()).isEmpty();

    // まだ書いていない
    var notYet = new NotImplementedYet("sample.countdown.endpoints.basics." + COUNT);
    probe.throwsFromEntry = notYet;
    var skeleton = runOnce(countdownEntry(table(false), 1).set(probe), nobody);
    assertThat(reasonOf(skeleton)).isEqualTo(new FailureReason.NotImplementedYet(notYet));

    // 値が壊れている（見本の入口は、count が整数でないと投げる）
    probe.throwsFromEntry = null;
    var broken =
        runOnce(
            countdownWith(table(false))
                .usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", "壊れた")))
                .set(probe),
            nobody);
    assertThat(((FailureReason.BehaviorThrew) reasonOf(broken)).error())
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(calls)
        .containsExactly(
            "entry", "complete", "entry", "complete", "entry", "complete", "entry", "complete");
  }

  @Test
  void 入口がnullを返すと_表も委譲の権限も呼ばずに失敗する() {
    var result =
        countdownEntry(table(false), 1)
            .set(
                new ScenarioDelegate<>() {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to, Actor actor) {
                    throw new AssertionError("呼ばれない");
                  }

                  @Override
                  public Context<Countdown, ResponseDirective> validateEntry(
                      Actor actor, String course, String sceneName, RawValues raw) {
                    return null;
                  }

                  @Override
                  public boolean authorize(
                      Actor actor, String domain, String usecase, String course, String sceneName) {
                    throw new AssertionError("呼ばれない");
                  }
                })
            .interactedBy(new SampleActor.Nobody());

    assertThat(((FailureReason.BehaviorThrew) reasonOf(result)).error())
        .isInstanceOf(NullPointerException.class);
    assertThat(calls).isEmpty();
  }

  @Test
  void 行き先がgoalを返すと_入口から始めても_成功で印はtrue_並びは始めのシーンとgoal_completeは1回() {
    var probe = new Probe();
    probe.unauthorizedReturns = COUNTED;

    var result = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.unauthorized()).isTrue();
    assertThat(success.performedScenario())
        .containsExactly(Context.just(new Countdown.Basics.システムは数を減らす(2)), COUNTED);
    assertThat(success.lastSceneContext()).isSameAs(COUNTED);
    assertThat(calls).filteredOn("complete"::equals).hasSize(1);
    assertThat(calls).doesNotContain("next");
  }

  @Test
  void 行き先がgoalを返すと_シーンから始めても_成功で印はtrue_並びは始めのシーンとgoal() {
    var probe = new Probe();
    probe.authorizeReturns = false;
    var goal =
        Context.<Countdown, ResponseDirective>withDirective(
            new Countdown.Goals.システムは数え終わったことを伝える(), new ResponseDirective.responseWith(401));
    probe.unauthorizedReturns = goal;

    var result =
        runOnce(
            countdownFrom(table(true), new Countdown.Basics.システムは数を減らす(5)).set(probe),
            new SampleActor.SignedIn(ME));

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.unauthorized()).isTrue();
    assertThat(success.performedScenario())
        .containsExactly(Context.just(new Countdown.Basics.システムは数を減らす(5)), goal);
    assertThat(calls).filteredOn("complete"::equals).hasSize(1);
    assertThat(calls).doesNotContain("next");
  }

  @Test
  void 行き先がnullなら_NotAuthorizedで_並びは始めのシーンだけ_completeは1回() {
    var probe = new Probe();

    var result = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario())
        .containsExactly(Context.just(new Countdown.Basics.システムは数を減らす(2)));
    assertThat(calls).filteredOn("complete"::equals).hasSize(1);
  }

  @Test
  void 行き先がgoalsでないシーンなら_指示が付いていても_NotAuthorized() {
    var probe = new Probe();

    probe.unauthorizedReturns = Context.just(new Countdown.Basics.システムは数を減らす(0));
    var basics = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());
    assertThat(reasonOf(basics)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(basics.performedScenario())
        .containsExactly(Context.just(new Countdown.Basics.システムは数を減らす(2)));

    probe.unauthorizedReturns =
        Context.withDirective(
            new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(2),
            new ResponseDirective.responseWith(401));
    var directed = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());
    assertThat(reasonOf(directed)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(directed.performedScenario()).hasSize(1);
  }

  @Test
  void 行き先が投げると_nextが投げたときと同じ種類の失敗() {
    var probe = new Probe();

    var notYet = new NotImplementedYet("sample.countdown.unauthorized");
    probe.throwsFromUnauthorized = notYet;
    var skeleton = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());
    assertThat(reasonOf(skeleton)).isEqualTo(new FailureReason.NotImplementedYet(notYet));
    assertThat(skeleton.performedScenario())
        .containsExactly(Context.just(new Countdown.Basics.システムは数を減らす(2)));

    var thrown = new IOException("つなげない");
    probe.throwsFromUnauthorized = thrown;
    var threw = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());
    assertThat(reasonOf(threw)).isEqualTo(new FailureReason.BehaviorThrew(thrown));

    var notFound = new SceneNotFound("sample.countdown.unauthorized");
    probe.throwsFromUnauthorized = notFound;
    var missing = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());
    assertThat(reasonOf(missing)).isEqualTo(new FailureReason.NoSuchScene(notFound));
  }

  @Test
  void 表が投げると_BehaviorThrew() {
    var thrown = new IllegalStateException("表が読めない");
    var probe = new Probe();

    var result =
        runOnce(
            countdownEntry(
                    (actor, course, sceneName) -> {
                      throw thrown;
                    },
                    2)
                .set(probe),
            new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.BehaviorThrew(thrown));
    assertThat(calls).containsExactly("entry", "complete");
  }

  @Test
  void 包んだ委譲でも_中の行き先が使われる() {
    var probe = new Probe();
    probe.unauthorizedReturns = COUNTED;
    var wrapped = new ScenarioDelegateWrapper<Countdown, ResponseDirective>(probe) {};

    var result = runOnce(countdownEntry(table(false), 2).set(wrapped), new SampleActor.Nobody());

    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
    assertThat(result.performedScenario().getLast()).isSameAs(COUNTED);
  }

  @Test
  void 権限が無く行き先へ進むときも_入口の1歩だけを上限の回数に数える() {
    var probe = new Probe();
    probe.unauthorizedReturns = COUNTED;

    withStepLimit(
        1,
        () -> {
          var result =
              countdownEntry((actor, course, sceneName) -> false, 2)
                  .set(probe)
                  .interactedBy(new SampleActor.Nobody());

          assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
        });
  }

  // ---- 委譲が無いとき

  @Test
  void 委譲が無いと_次へ進むと_IllegalStateExceptionで失敗する() {
    var result =
        ListConversations.Basics.システムは参加している会話の一覧を取得する().interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(((FailureReason.BehaviorThrew) reason).error())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("messaging.listConversations");
    assertThat(result.performedScenario()).hasSize(1);
  }

  @Test
  void 委譲が無いと_入口も_IllegalStateExceptionで失敗する() {
    var result = listingEntry("basics", ENTRY).interactedBy(new SampleActor.SignedIn(ME));

    assertThat(((FailureReason.BehaviorThrew) reasonOf(result)).error())
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("messaging.listConversations");
  }

  @Test
  void 委譲が無いと_委譲の権限はだれでも可() {
    // 表がだれでも通すなら、だれでもない人でも、委譲が無ければ、断らない。ゴールから始めるので、振る舞いは要らない
    var result =
        UsecaseFactory.<ListConversations, ResponseDirective>of(
                "messaging", "listConversations", (actor, course, sceneName) -> true)
            .create(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める())
            .interactedBy(new SampleActor.Nobody());

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isFalse();
  }

  @Test
  void 委譲が無くても_表が断れば断る() {
    var result =
        ListConversations.Goals.サインインしていない場合_システムはサインインを求める()
            .interactedBy(new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
  }

  // ---- 振る舞いの渡し方（set だけ）

  @Test
  void setは_自分を返す() {
    var usecase = Countdown.Basics.システムは数を減らす(1);
    var behavior = new CountdownBehavior();

    assertThat(usecase.set(behavior)).isSameAs(usecase);
    assertThat(usecase.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThat(behavior.calls()).isEqualTo(2);
  }

  @Test
  void あとからsetしたものが勝つ_2回setしたとき() {
    var first = new CountdownBehavior();
    var second = new CountdownBehavior();

    Countdown.Basics.システムは数を減らす(1)
        .set(first)
        .set(second)
        .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(first.calls()).isZero();
    assertThat(second.calls()).isEqualTo(2);
  }

  @Test
  void setにnullは渡せない() {
    assertThatThrownBy(() -> Countdown.Basics.システムは数を減らす(1).set(null))
        .isInstanceOf(NullPointerException.class);
  }

  // ---- 呼ぶたびに、新しい Usecase と id

  @Test
  void シーンを呼ぶたびに_新しいUsecaseで_1つ目に渡した振る舞いは2つ目に効かない() {
    var first = Countdown.Basics.システムは数を減らす(1);
    var second = Countdown.Basics.システムは数を減らす(1);

    assertThat(first).isNotSameAs(second);
    first.set(new CountdownBehavior());
    assertThat(first.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThat(reasonOf(second.interactedBy(new SampleActor.SignedIn(ME))))
        .isInstanceOf(FailureReason.BehaviorThrew.class);
  }

  @Test
  void 入口から作るたびにも_新しいUsecase() {
    var first = countdownEntry(1);
    var second = countdownEntry(1);

    assertThat(first).isNotSameAs(second);
    assertThat(first.id()).isNotEqualTo(second.id());
    first.set(new CountdownBehavior());
    assertThat(first.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThat(reasonOf(second.interactedBy(new SampleActor.SignedIn(ME))))
        .isInstanceOf(FailureReason.BehaviorThrew.class);
  }

  @Test
  void 呼ぶたびに_idが違い_空でない() {
    var first = Countdown.Basics.システムは数を減らす(1);
    var second = Countdown.Basics.システムは数を減らす(1);

    assertThat(first.id()).isNotBlank();
    assertThat(second.id()).isNotBlank();
    assertThat(first.id()).isNotEqualTo(second.id());
    assertThat(first.set(new CountdownBehavior()).interactedBy(new SampleActor.SignedIn(ME)).id())
        .isEqualTo(first.id());
  }

  @Test
  void withIdは_idを変えた写しを返し_もとは変わらない_委譲は引き継ぐ() {
    var original = Countdown.Basics.システムは数を減らす(1).set(new CountdownBehavior());
    var originalId = original.id();

    var copy = original.withId("given-id");

    assertThat(copy).isNotSameAs(original);
    assertThat(copy.id()).isEqualTo("given-id");
    assertThat(original.id()).isEqualTo(originalId);
    assertThat(copy.interactedBy(new SampleActor.SignedIn(ME)).id()).isEqualTo("given-id");
    assertThat(original.interactedBy(new SampleActor.SignedIn(ME)).id()).isEqualTo(originalId);
    assertThat(copy.scene()).isEqualTo(original.scene());
    assertThat(copy.course()).isEqualTo(original.course());
  }

  // ---- 名前と場所

  @Test
  void シーンから作ったUsecaseの名前() {
    var usecase = ListConversations.Basics.ユーザは会話の一覧を開く();

    assertThat(usecase.domain()).isEqualTo("messaging");
    assertThat(usecase.name()).isEqualTo("listConversations");
    assertThat(usecase.course()).isEqualTo("basics");
    assertThat(usecase.scene()).isEqualTo("ユーザは会話の一覧を開く");
    assertThat(usecase.startsFromEntry()).isFalse();
    assertThat(usecase).hasToString("messaging.listConversations");
  }

  @Test
  void 入口から作ったUsecaseの名前は_外から来たまま() {
    var usecase = listingEntry("basics", "無い");

    assertThat(usecase.course()).isEqualTo("basics");
    assertThat(usecase.scene()).isEqualTo("無い");
    assertThat(usecase.startsFromEntry()).isTrue();
  }

  @Test
  void 場所の名前() {
    var usecase = ListConversations.Basics.ユーザは会話の一覧を開く();
    var scene = new ListConversations.Basics.ユーザは会話の一覧を開く();

    assertThat(usecase.pathOf(scene)).isEqualTo("messaging.listConversations.basics.ユーザは会話の一覧を開く");
    assertThat(Usecase.pathOf("messaging", "listConversations", scene))
        .isEqualTo(usecase.pathOf(scene));
    assertThat(usecase.entryPathOf("basics", "x"))
        .isEqualTo("messaging.listConversations.endpoints.basics.x");
    assertThat(Usecase.entryPathOf("messaging", "listConversations", "basics", "x"))
        .isEqualTo(usecase.entryPathOf("basics", "x"));
  }

  // ---- 上限と時刻

  @Test
  void 上限を越えると_止まる() {
    var behavior = new CountdownBehavior();

    withStepLimit(
        5,
        () -> {
          var result =
              Countdown.Basics.システムは数を減らす(-1)
                  .set(behavior)
                  .interactedBy(new SampleActor.SignedIn(ME));

          assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(5));
          assertThat(behavior.calls()).isEqualTo(5);
          assertThat(result.performedScenario()).hasSize(6);
        });
  }

  @Test
  void 入口も_上限の回数に入る() {
    var behavior = new CountdownBehavior();

    withStepLimit(
        1,
        () -> {
          var result = countdownEntry(2).set(behavior).interactedBy(new SampleActor.SignedIn(ME));

          assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(1));
          assertThat(behavior.calls()).isEqualTo(1);
        });
  }

  @Test
  void 既定の上限100で_回り続けずに止まる() {
    var behavior = new CountdownBehavior();
    assertThat(Robustive.stepLimit()).isEqualTo(100);

    var result =
        Countdown.Basics.システムは数を減らす(-1).set(behavior).interactedBy(new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(100));
    assertThat(behavior.calls()).isEqualTo(100);
  }

  @Test
  void 上限は_流し始めるときに読み_流している途中で変えても_その実行には効かない() {
    var behavior = new CountdownBehavior();
    var changed = new AtomicInteger();

    withStepLimit(
        5,
        () -> {
          var result =
              Countdown.Basics.システムは数を減らす(-1)
                  .set((to, actor) -> {
                    if (changed.getAndIncrement() == 0) {
                      Robustive.setStepLimit(1_000);
                    }
                    return behavior.next(to, actor);
                  })
                  .interactedBy(new SampleActor.SignedIn(ME));

          assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(5));
          assertThat(behavior.calls()).isEqualTo(5);
          // 次に流すものからは、効く
          assertThat(Robustive.stepLimit()).isEqualTo(1_000);
        });
  }

  @Test
  void 始めた時刻と終えた時刻は_その場で読み_前後の関係が保たれる() {
    var before = Instant.now();
    var result =
        Countdown.Basics.システムは数を減らす(2)
            .set(new CountdownBehavior())
            .interactedBy(new SampleActor.SignedIn(ME));
    var after = Instant.now();

    assertThat(result.startAt()).isAfterOrEqualTo(before);
    assertThat(result.endAt()).isAfterOrEqualTo(result.startAt());
    assertThat(result.endAt()).isBeforeOrEqualTo(after);
  }

  // ---- complete

  /** 1 回流し、complete が、ちょうど 1 回、返したのと同じ結果で呼ばれたことを確かめる */
  private <S extends Scenes, D> InteractResult<S, D> runOnce(Usecase<S, D> usecase, Actor actor) {
    int before = completed.size();
    InteractResult<S, D> result = usecase.interactedBy(actor);
    assertThat(completed).hasSize(before + 1);
    assertThat(completed.getLast()).isSameAs(result);
    return result;
  }

  @Test
  void completeは_成功でも失敗でも_ちょうど1回_返したのと同じ結果で呼ばれる() {
    var signedIn = new SampleActor.SignedIn(ME);
    List<InteractResult<?, ?>> results = new ArrayList<>();
    results.add(runOnce(listingEntry("basics", ENTRY).set(rec(listing(a -> MINE))), signedIn));
    results.add(
        runOnce(
            listingEntry("basics", ENTRY).set(rec(listing(a -> MINE))), new SampleActor.Guest(ME)));
    results.add(runOnce(listingEntry("basics", "無い").set(rec(listing(a -> MINE))), signedIn));
    results.add(
        runOnce(ListConversations.Basics.ユーザは会話の一覧を開く().set(rec(listing(a -> MINE))), signedIn));
    results.add(runOnce(listingEntry("basics", ENTRY).set(rec(skeleton())), signedIn));
    results.add(
        runOnce(
            listingEntry("basics", ENTRY)
                .set(
                    rec(
                        listing(a -> {
                          throw new IOException();
                        }))),
            signedIn));
    withStepLimit(
        2,
        () ->
            results.add(
                runOnce(
                    Countdown.Basics.システムは数を減らす(-1).set(rec(new CountdownBehavior())), signedIn)));

    assertThat(completed).hasSize(results.size());
    for (int i = 0; i < results.size(); i++) {
      assertThat(completed.get(i)).isSameAs(results.get(i));
    }
    assertThat(completed)
        .filteredOn(InteractResult.Failure.class::isInstance)
        .<Class<?>>extracting(result -> ((InteractResult.Failure<?, ?>) result).reason().getClass())
        .containsExactly(
            FailureReason.NotAuthorized.class,
            FailureReason.NoSuchScene.class,
            FailureReason.NotRunHere.class,
            FailureReason.NotImplementedYet.class,
            FailureReason.BehaviorThrew.class,
            FailureReason.StepLimitExceeded.class);
  }

  @Test
  void 権限で断ったときも_completeはちょうど1回呼ばれる() {
    var result =
        runOnce(
            ListConversations.Basics.システムは参加している会話の一覧を取得する().set(rec(listing(a -> MINE))),
            new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(completed).hasSize(1);
  }

  @Test
  void completeが投げると_そのまま出て_2回目は呼ばない() {
    var calls = new AtomicInteger();
    var thrown = new IllegalStateException("ログに書けない");
    var usecase =
        Countdown.Basics.システムは数を減らす(1)
            .set(
                new ScenarioDelegateWrapper<>(new CountdownBehavior()) {
                  @Override
                  public void complete(InteractResult<Countdown, ResponseDirective> r) {
                    calls.incrementAndGet();
                    throw thrown;
                  }
                });

    assertThatThrownBy(() -> usecase.interactedBy(new SampleActor.SignedIn(ME))).isSameAs(thrown);
    assertThat(calls).hasValue(1);
  }

  /** 振る舞いが投げる Error（試験のためだけ） */
  static final class Boom extends Error {
    Boom() {
      super("試験の Error");
    }
  }

  @Test
  void 振る舞いのErrorは_捕まえず_completeも呼ばない() {
    var boom = new Boom();
    var usecase =
        Countdown.Basics.システムは数を減らす(1)
            .set(
                rec((to, actor) -> {
                  throw boom;
                }));

    assertThatThrownBy(() -> usecase.interactedBy(new SampleActor.SignedIn(ME))).isSameAs(boom);
    assertThat(completed).isEmpty();
  }

  // ---- スレッド

  @Test
  void 別々のUsecaseを_どのスレッドから_同時に流してもよい() throws Exception {
    var tasks = 32;
    try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
      List<Future<InteractResult<Countdown, ResponseDirective>>> futures = new ArrayList<>();
      List<String> ids = new ArrayList<>();
      for (int i = 0; i < tasks; i++) {
        long count = i % 13;
        var usecase = Countdown.Basics.システムは数を減らす(count).set(rec(new CountdownBehavior()));
        ids.add(usecase.id());
        futures.add(pool.submit(() -> usecase.interactedBy(new SampleActor.SignedIn(ME))));
      }
      for (int i = 0; i < tasks; i++) {
        var result = futures.get(i).get();
        assertThat(result).isInstanceOf(InteractResult.Success.class);
        assertThat(result.id()).isEqualTo(ids.get(i));
        assertThat(result.performedScenario()).hasSize((i % 13) + 2);
      }
    }
    assertThat(completed).hasSize(tasks);
  }

  // ---- switch で、漏れなく扱える

  @Test
  void 結果と失敗の種類は_defaultなしのswitchで扱える() {
    var result = runEntry(new SampleActor.Guest(ME), accountId -> MINE, "basics", ENTRY);

    assertThat(statusOf(result)).isEqualTo(401);
  }

  /** 利用側（プロダクト）の Usecase API での状態の番号の対応（FailureReason の表）を、default なしの switch で書いた見本 */
  private static int statusOf(InteractResult<ListConversations, ResponseDirective> result) {
    return switch (result) {
      case InteractResult.Success<ListConversations, ResponseDirective> success ->
          success.lastSceneContext().directive()
                  instanceof ResponseDirective.responseWith(long statusCode)
              ? (int) statusCode
              : 200;
      case InteractResult.Failure<ListConversations, ResponseDirective> failure ->
          switch (failure.reason()) {
            case FailureReason.NotAuthorized r -> 401;
            case FailureReason.NoSuchScene r -> 404;
            case FailureReason.NotRunHere r -> 500;
            case FailureReason.NotImplementedYet r -> 500;
            case FailureReason.BehaviorThrew r -> 500;
            case FailureReason.StepLimitExceeded r -> 500;
          };
    };
  }

  /** 骨組みのまま（道具が作った形の、まだ書いていない振る舞い） */
  private static io.github.robustive.sample.skeleton.ListConversationsDelegate skeleton() {
    return new io.github.robustive.sample.skeleton.ListConversationsDelegate(who ->
        new io.github.robustive.sample.skeleton.ListConversationsBehavior(
            new io.github.robustive.sample.skeleton.ListConversationsBehavior.Deps(), who));
  }
}
