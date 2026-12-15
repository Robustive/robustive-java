package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsSkeleton;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.io.IOException;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ScenarioTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final Scenario scenario = new Scenario();
  private final List<Result<?, ?>> completed = new ArrayList<>();
  private final Completion record = completed::add;

  private static ListConversationsBehavior listing(
      SampleActor actor, ListConversationsBehavior.ConversationQuery query) {
    return new ListConversationsBehavior(actor, new ListConversationsBehavior.Deps(query));
  }

  private static Start<ListConversations> entry(String course, String scene) {
    return Start.fromEntry(course, scene, RawValues.empty());
  }

  private Result<ListConversations, ResponseDirective> runListing(
      SampleActor actor,
      ListConversationsBehavior.ConversationQuery query,
      Start<ListConversations> start) {
    return scenario.run("run-1", actor, listing(actor, query), start, record);
  }

  private static FailureReason reasonOf(Result<?, ?> result) {
    assertThat(result).isInstanceOf(Result.Failure.class);
    return ((Result.Failure<?, ?>) result).reason();
  }

  // ---- 成功

  @Test
  void 入口から_ゴールまで流れる() {
    var actor = new SampleActor.SignedIn(ME);
    var result =
        runListing(
            actor,
            accountId -> {
              assertThat(accountId).isEqualTo(ME);
              return MINE;
            },
            entry("basics", ENTRY));

    assertThat(result).isInstanceOf(Result.Success.class);
    var success = (Result.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.last()).isEqualTo(Context.just(new ListConversations.システムは会話の一覧を表示する(MINE)));
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.id()).isEqualTo("run-1");
    assertThat(success.usecase()).isEqualTo(new Usecase("messaging", "listConversations"));
    assertThat(success.actor()).isSameAs(actor);
    assertThat(success.start()).isEqualTo(entry("basics", ENTRY));
    assertThat(success.elapsed().isNegative()).isFalse();
  }

  @Test
  void 入口が_指示を添えたゴールを返すと_そこで止まる() {
    var called = new AtomicInteger();
    var result =
        runListing(
            new SampleActor.Guest(),
            accountId -> {
              called.incrementAndGet();
              return MINE;
            },
            entry("basics", ENTRY));

    var success = (Result.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performed()).hasSize(1);
    assertThat(success.last().scene())
        .isEqualTo(new ListConversations.サインインしていない場合_システムはサインインを求める());
    assertThat(success.last().directive()).isEqualTo(new ResponseDirective.responseWith(401));
    assertThat(called).hasValue(0);
  }

  @Test
  void basicsのシーンから_ゴールまで流れる() {
    var behavior = new CountdownBehavior();
    Result<Countdown, ResponseDirective> result =
        scenario.run(
            "run-2",
            new SampleActor.SignedIn(ME),
            behavior,
            Start.fromScene(new Countdown.システムは数を減らす(3)),
            record);

    var success = (Result.Success<Countdown, ResponseDirective>) result;
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new Countdown.システムは数を減らす(3),
            new Countdown.システムは数を減らす(2),
            new Countdown.システムは数を減らす(1),
            new Countdown.システムは数を減らす(0),
            new Countdown.システムは数え終わったことを伝える());
    assertThat(success.performed()).extracting(Context::course).last().isEqualTo(Course.goals);
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void 指示のあるコンテキストで_ゴールでなくても止まる() {
    var behavior = new CountdownBehavior();
    var result =
        scenario.run(
            "run-3",
            new SampleActor.SignedIn(ME),
            behavior,
            Start.fromEntry("basics", "システムは数を減らす", RawValues.of(Map.of("count", 15))),
            record);

    var success = (Result.Success<Countdown, ResponseDirective>) result;
    assertThat(success.last().scene()).isEqualTo(new Countdown.不吉な数の場合_システムは数えるのをやめる(13));
    assertThat(success.last().course()).isEqualTo(Course.alternatives);
    assertThat(success.last().directive()).isEqualTo(new ResponseDirective.responseWith(409));
    // 入口 1 回と、15 → 14、14 → 13、13 → 止める、の 3 回。止まったあとは、呼ばない
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void ゴールのシーンから始めると_振る舞いを呼ばずに成功する() {
    var behavior = new CountdownBehavior();
    var result =
        scenario.run(
            "run-4",
            new SampleActor.SignedIn(ME),
            behavior,
            Start.fromScene(new Countdown.システムは数え終わったことを伝える()),
            record);

    assertThat(result).isInstanceOf(Result.Success.class);
    assertThat(behavior.calls()).isZero();
  }

  // ---- 失敗

  @Test
  void 権限が無いと_振る舞いを呼ばずに断る() {
    var called = new AtomicInteger();
    var result =
        runListing(
            new SampleActor.Nobody(),
            accountId -> {
              called.incrementAndGet();
              return MINE;
            },
            entry("basics", ENTRY));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performed()).isEmpty();
    assertThat(called).hasValue(0);
  }

  @Test
  void 権限が無いと_入口も呼ばない() {
    var behavior = new CountdownBehavior();
    scenario.run(
        "run-5",
        new SampleActor.Nobody(),
        behavior,
        Start.fromEntry("basics", "システムは数を減らす", RawValues.of(Map.of("count", 1))),
        record);

    assertThat(behavior.calls()).isZero();
  }

  @Test
  void 無い入口は_シーンが無い() {
    var result = runListing(new SampleActor.SignedIn(ME), accountId -> MINE, entry("basics", "無い"));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(((FailureReason.NoSuchScene) reason).error().where())
        .isEqualTo("messaging.listConversations.endpoints.basics.無い");
    assertThat(result.performed()).isEmpty();
  }

  @Test
  void ゴールの道は_シーンが無い() {
    var result =
        runListing(
            new SampleActor.SignedIn(ME), accountId -> MINE, entry("goals", "システムは会話の一覧を表示する"));

    assertThat(reasonOf(result)).isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void フロントのシーンを入口に指すと_シーンが無い() {
    var result =
        runListing(
            new SampleActor.SignedIn(ME), accountId -> MINE, entry("basics", "ユーザは会話の一覧を開く"));

    assertThat(reasonOf(result)).isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 入口のコースが違うと_シーンが無い() {
    var result =
        runListing(new SampleActor.SignedIn(ME), accountId -> MINE, entry("alternatives", ENTRY));

    assertThat(reasonOf(result)).isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void フロントのシーンに着くと_ここでは動かない() {
    var result =
        runListing(
            new SampleActor.SignedIn(ME),
            accountId -> MINE,
            Start.fromScene(new ListConversations.ユーザは会話の一覧を開く()));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotRunHere.class);
    assertThat(((FailureReason.NotRunHere) reason).error().where())
        .isEqualTo("messaging.listConversations.basics.ユーザは会話の一覧を開く");
    var failure = (Result.Failure<ListConversations, ResponseDirective>) result;
    assertThat(failure.lastPerformed())
        .contains(Context.just(new ListConversations.ユーザは会話の一覧を開く()));
  }

  @Test
  void 骨組みのままだと_まだ書いていない() {
    var actor = new SampleActor.SignedIn(ME);
    var result =
        scenario.run(
            "run-6", actor, new ListConversationsSkeleton(actor), entry("basics", ENTRY), record);

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where()).contains("endpoints");
  }

  @Test
  void 振る舞いが投げた検査される例外は_そのまま失敗に持つ() {
    var thrown = new IOException("つなげない");
    var result =
        runListing(
            new SampleActor.SignedIn(ME),
            accountId -> {
              throw thrown;
            },
            entry("basics", ENTRY));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(((FailureReason.BehaviorThrew) reason).error()).isSameAs(thrown);
    var failure = (Result.Failure<ListConversations, ResponseDirective>) result;
    assertThat(failure.lastPerformed())
        .contains(Context.just(new ListConversations.システムは参加している会話の一覧を取得する(ME)));
  }

  @Test
  void 振る舞いが投げた実行時の例外も_そのまま失敗に持つ() {
    var thrown = new IllegalStateException("壊れた");
    var result =
        runListing(
            new SampleActor.SignedIn(ME),
            accountId -> {
              throw thrown;
            },
            entry("basics", ENTRY));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.BehaviorThrew(thrown));
  }

  @Test
  void 割り込まれたら_失敗にして_割り込みの印を立て直す() {
    var thrown = new InterruptedException();
    try {
      var result =
          runListing(
              new SampleActor.SignedIn(ME),
              accountId -> {
                throw thrown;
              },
              entry("basics", ENTRY));

      assertThat(reasonOf(result)).isEqualTo(new FailureReason.BehaviorThrew(thrown));
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    } finally {
      Thread.interrupted();
    }
  }

  @Test
  void 振る舞いがnullを返すと_失敗になる() {
    var result =
        scenario.run(
            "run-7",
            new SampleActor.SignedIn(ME),
            new Choreography<Countdown, ResponseDirective>() {
              @Override
              public Usecase usecase() {
                return Countdown.USECASE;
              }

              @Override
              public Context<Countdown, ResponseDirective> next(Countdown scene) {
                return null;
              }

              @Override
              public Context<Countdown, ResponseDirective> entry(
                  String course, String sceneName, RawValues raw) {
                return null;
              }
            },
            Start.fromScene(new Countdown.システムは数を減らす(1)),
            record);

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(((FailureReason.BehaviorThrew) reason).error())
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void 上限を越えると_止まる() {
    var behavior = new CountdownBehavior();
    var limited = new Scenario(5, InstantSource.system());
    var result =
        limited.run(
            "run-8",
            new SampleActor.SignedIn(ME),
            behavior,
            Start.fromScene(new Countdown.システムは数を減らす(-1)),
            record);

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(5));
    assertThat(behavior.calls()).isEqualTo(5);
    assertThat(result.performed()).hasSize(6);
  }

  @Test
  void 入口も_上限の回数に入る() {
    var behavior = new CountdownBehavior();
    var limited = new Scenario(1, InstantSource.system());
    var result =
        limited.run(
            "run-9",
            new SampleActor.SignedIn(ME),
            behavior,
            Start.fromEntry("basics", "システムは数を減らす", RawValues.of(Map.of("count", 2))),
            record);

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(1));
    assertThat(behavior.calls()).isEqualTo(1);
  }

  @Test
  void 既定の上限で_回り続けずに止まる() {
    var behavior = new CountdownBehavior();
    var result =
        scenario.run(
            "run-10",
            new SampleActor.SignedIn(ME),
            behavior,
            Start.fromScene(new Countdown.システムは数を減らす(-1)),
            record);

    assertThat(reasonOf(result))
        .isEqualTo(new FailureReason.StepLimitExceeded(Scenario.DEFAULT_STEP_LIMIT));
  }

  @Test
  void 上限は1以上() {
    assertThatThrownBy(() -> new Scenario(0, InstantSource.system()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  // ---- 完了の受け口

  @Test
  void 完了の受け口は_成功でも失敗でも_1回だけ呼ばれ_返す結果と同じものを受ける() {
    var signedIn = new SampleActor.SignedIn(ME);
    List<Result<?, ?>> results = new ArrayList<>();
    results.add(runListing(signedIn, accountId -> MINE, entry("basics", ENTRY)));
    results.add(runListing(new SampleActor.Nobody(), accountId -> MINE, entry("basics", ENTRY)));
    results.add(runListing(signedIn, accountId -> MINE, entry("basics", "無い")));
    results.add(
        runListing(
            signedIn, accountId -> MINE, Start.fromScene(new ListConversations.ユーザは会話の一覧を開く())));
    results.add(
        scenario.run(
            "run-11",
            signedIn,
            new ListConversationsSkeleton(signedIn),
            entry("basics", ENTRY),
            record));
    results.add(
        runListing(
            signedIn,
            accountId -> {
              throw new IOException();
            },
            entry("basics", ENTRY)));
    results.add(
        new Scenario(2, InstantSource.system())
            .run(
                "run-12",
                signedIn,
                new CountdownBehavior(),
                Start.fromScene(new Countdown.システムは数を減らす(-1)),
                record));

    assertThat(completed).hasSize(results.size());
    for (int i = 0; i < results.size(); i++) {
      assertThat(completed.get(i)).isSameAs(results.get(i));
    }
    assertThat(completed)
        .filteredOn(Result.Failure.class::isInstance)
        .<Class<?>>extracting(result -> ((Result.Failure<?, ?>) result).reason().getClass())
        .containsExactly(
            FailureReason.NotAuthorized.class,
            FailureReason.NoSuchScene.class,
            FailureReason.NotRunHere.class,
            FailureReason.NotImplementedYet.class,
            FailureReason.BehaviorThrew.class,
            FailureReason.StepLimitExceeded.class);
  }

  @Test
  void 完了の受け口が投げると_そのまま出て_2回目は呼ばない() {
    var calls = new AtomicInteger();
    var thrown = new IllegalStateException("ログに書けない");
    var signedIn = new SampleActor.SignedIn(ME);

    assertThatThrownBy(() ->
            scenario.run(
                "run-13",
                signedIn,
                listing(signedIn, accountId -> MINE),
                entry("basics", ENTRY),
                result -> {
                  calls.incrementAndGet();
                  throw thrown;
                }))
        .isSameAs(thrown);
    assertThat(calls).hasValue(1);
  }

  @Test
  void 始めた時刻は_渡した時計で読む() {
    var at = Instant.parse("2026-12-12T00:00:00.000Z");
    var result =
        new Scenario(10, InstantSource.fixed(at))
            .run(
                "run-14",
                new SampleActor.SignedIn(ME),
                new CountdownBehavior(),
                Start.fromScene(new Countdown.システムは数を減らす(0)),
                Completion.NONE);

    assertThat(result.startedAt()).isEqualTo(at);
  }

  // ---- スレッド

  @Test
  void どのスレッドから_同時に呼んでもよい() throws Exception {
    var tasks = 32;
    try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
      List<Future<Result<Countdown, ResponseDirective>>> futures = new ArrayList<>();
      for (int i = 0; i < tasks; i++) {
        long count = i;
        futures.add(
            pool.submit(() ->
                scenario.run(
                    "run-" + count,
                    new SampleActor.SignedIn(ME),
                    new CountdownBehavior(),
                    Start.fromScene(new Countdown.システムは数を減らす(count % 13)),
                    Completion.NONE)));
      }
      for (int i = 0; i < tasks; i++) {
        var result = futures.get(i).get();
        assertThat(result).isInstanceOf(Result.Success.class);
        assertThat(result.id()).isEqualTo("run-" + i);
        assertThat(result.performed()).hasSize((int) (i % 13) + 2);
      }
    }
  }

  // ---- switch で、漏れなく扱える

  @Test
  void 結果と失敗の種類は_defaultなしのswitchで扱える() {
    var result = runListing(new SampleActor.Nobody(), accountId -> MINE, entry("basics", ENTRY));

    assertThat(statusOf(result)).isEqualTo(401);
  }

  /** 利用側（プロダクト）の Usecase API での状態の番号の対応（FailureReason の表）を、default なしの switch で書いた見本 */
  private static int statusOf(Result<ListConversations, ResponseDirective> result) {
    return switch (result) {
      case Result.Success<ListConversations, ResponseDirective> success ->
          success.last().directive() instanceof ResponseDirective.responseWith(int statusCode)
              ? statusCode
              : 200;
      case Result.Failure<ListConversations, ResponseDirective> failure ->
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
}
