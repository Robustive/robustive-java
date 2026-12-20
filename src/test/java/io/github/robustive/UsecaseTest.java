package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownScenario;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsSkeleton;
import io.github.robustive.sample.R;
import io.github.robustive.sample.R.Requirements;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import io.github.robustive.sample.SampleActorKind;
import io.github.robustive.sample.SampleAuthorizer;
import java.io.IOException;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * {@link Usecase#interactedBy} の流れ（入口、権限、権限が無いときの行き先、ゴールまで、失敗の種類、上限、時計、{@link Scenario#complete}）
 */
class UsecaseTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  /** {@link Scenario#complete} が受けた結果（受けた順） */
  private final List<InteractResult<?, ?>> completed = new CopyOnWriteArrayList<>();

  /** 振る舞いは set で渡す。complete を記録する */
  private final R R = new R(recordingRequirements());

  /** complete を記録する、素の Scenario の作り方 */
  private <S extends Scenes, D> ScenarioFactory<S, D> recording() {
    return (domain, usecase, id) ->
        new Scenario<>(domain, usecase, id) {
          @Override
          public void complete(InteractResult<S, D> result) {
            completed.add(result);
            super.complete(result);
          }
        };
  }

  private Requirements recordingRequirements() {
    return new Requirements(
        new Requirements.Messaging(recording()), new Requirements.Sample(recording()));
  }

  /** countdown を、Scenario を継いだクラスが持つ形で、complete を記録する作り方 */
  private ScenarioFactory<Countdown, ResponseDirective> recordingCountdown(
      CountdownBehavior behavior) {
    return (domain, usecase, id) ->
        new CountdownScenario(domain, usecase, id, behavior) {
          @Override
          public void complete(InteractResult<Countdown, ResponseDirective> result) {
            completed.add(result);
            super.complete(result);
          }
        };
  }

  private static ListConversationsBehavior listing(ListConversationsBehavior.ConversationQuery q) {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(q));
  }

  /**
   * 入口から作るための、型の付いた登録（{@code R} と同じ名前と、同じ作り方。complete を記録する）。見本の {@code R} は、{@code register}
   * の結果を外に出さないので、ここで持つ
   */
  private final class Entries extends Robustive {
    final UsecaseFactory<ListConversations, ResponseDirective> listConversations;
    final UsecaseFactory<Countdown, ResponseDirective> countdown;

    /** 見本の {@code R} と同じ表（{@link SampleAuthorizer}） */
    Entries() {
      this(new SampleAuthorizer());
    }

    Entries(Authorizer authorizer) {
      this.listConversations = register("messaging", "listConversations", recording(), authorizer);
      this.countdown = register("sample", "countdown", recording(), authorizer);
    }
  }

  private final Entries entries = new Entries();

  private Usecase<ListConversations, ResponseDirective> listingEntry(String course, String scene) {
    return entries.listConversations.usecaseFrom(course, scene, RawValues.empty());
  }

  private Usecase<Countdown, ResponseDirective> countdownEntry(long count) {
    return entries.countdown.usecaseFrom(
        "basics", "システムは数を減らす", RawValues.of(Map.of("count", count)));
  }

  /** 入口から、書いてある振る舞いで流す */
  private InteractResult<ListConversations, ResponseDirective> runEntry(
      Actor actor, ListConversationsBehavior.ConversationQuery query, String course, String scene) {
    return listingEntry(course, scene).set(listing(query)).interactedBy(actor);
  }

  private static FailureReason reasonOf(InteractResult<?, ?> result) {
    assertThat(result).isInstanceOf(InteractResult.Failure.class);
    return ((InteractResult.Failure<?, ?>) result).reason();
  }

  // ---- 成功

  @Test
  void Rの形_シーンから_ゴールまで流れる() {
    var actor = new SampleActor.SignedIn(ME);
    Usecase<ListConversations, ResponseDirective> usecase =
        R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(ME);

    InteractResult<ListConversations, ResponseDirective> result =
        usecase.set(listing(accountId -> MINE)).interactedBy(actor);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    var success = (InteractResult.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.lastSceneContext())
        .isEqualTo(Context.just(new ListConversations.システムは会話の一覧を表示する(MINE)));
    assertThat(success.lastSceneContext().course()).isEqualTo(Course.goals);
    assertThat(success.id()).isEqualTo(usecase.id());
    assertThat(success.domain()).isEqualTo("messaging");
    assertThat(success.usecase()).isEqualTo("listConversations");
    assertThat(success.actor()).isSameAs(actor);
    assertThat(success.elapsed().isNegative()).isFalse();
    assertThat(success.endAt()).isAfterOrEqualTo(success.startAt());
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
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.actor()).isSameAs(actor);
  }

  @Test
  void basicsのシーンから_ゴールまで流れる_Scenarioを継いだクラスが振る舞いを持つ形() {
    var behavior = new CountdownBehavior();
    var R =
        new R(
            Requirements.plain()
                .withSample(sample -> sample.withCountdown(recordingCountdown(behavior))));

    var result = R.sample.countdown.basics.システムは数を減らす(3).interactedBy(new SampleActor.SignedIn(ME));

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new Countdown.システムは数を減らす(3),
            new Countdown.システムは数を減らす(2),
            new Countdown.システムは数を減らす(1),
            new Countdown.システムは数を減らす(0),
            new Countdown.システムは数え終わったことを伝える());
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
        .isEqualTo(new Countdown.不吉な数の場合_システムは数えるのをやめる(13));
    assertThat(success.lastSceneContext().course()).isEqualTo(Course.alternatives);
    assertThat(success.lastSceneContext().directive())
        .isEqualTo(new ResponseDirective.responseWith(409));
    // 入口 1 回と、15 → 14、14 → 13、13 → 止める、の 3 回。止まったあとは、呼ばない
    assertThat(behavior.calls()).isEqualTo(4);
  }

  @Test
  void ゴールのシーンから始めると_振る舞いを呼ばずに成功する() {
    var behavior = new CountdownBehavior();
    var result =
        R.sample
            .countdown
            .goals
            .システムは数え終わったことを伝える()
            .set(behavior)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario()).hasSize(1);
    assertThat(behavior.calls()).isZero();
  }

  @Test
  void 同じUsecaseを2回流してもよく_状態を持ち越さない() {
    var behavior = new CountdownBehavior();
    var usecase = R.sample.countdown.basics.システムは数を減らす(2).set(behavior);
    var actor = new SampleActor.SignedIn(ME);

    var first = usecase.interactedBy(actor);
    var second = usecase.interactedBy(actor);

    assertThat(first).isInstanceOf(InteractResult.Success.class);
    assertThat(second).isInstanceOf(InteractResult.Success.class);
    assertThat(second.performedScenario()).isEqualTo(first.performedScenario());
    assertThat(second.performedScenario()).hasSize(4);
    assertThat(behavior.calls()).isEqualTo(6);
  }

  // ---- 失敗

  @Test
  void 入口が_サインインしていない人に_サインインを求めるゴールを返すと_権限を確かめずにそこで終える() {
    var called = new AtomicInteger();
    var result =
        runEntry(
            new SampleActor.Nobody(),
            accountId -> {
              called.incrementAndGet();
              return MINE;
            },
            "basics",
            ENTRY);

    var success = (InteractResult.Success<ListConversations, ResponseDirective>) result;
    // 表はだれでもない人を断るが、入口が終わりのシーンを返したので、表を通らずに終える。権限で断った印は付かない
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario())
        .containsExactly(
            Context.withDirective(
                new ListConversations.サインインしていない場合_システムはサインインを求める(),
                new ResponseDirective.responseWith(401)));
    assertThat(called).hasValue(0);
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
    // 入口は、権限の確かめより先に呼ばれ、アクターから名義を足して、始めのシーンを作る。並びは、その 1 つ
    var started =
        Context.<ListConversations, ResponseDirective>just(
            new ListConversations.システムは参加している会話の一覧を取得する(ME));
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
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(
                listing(accountId -> {
                  called.incrementAndGet();
                  return MINE;
                }))
            .interactedBy(new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new ListConversations.システムは参加している会話の一覧を取得する(ME));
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
        .containsExactly(new Countdown.システムは数を減らす(1));
    // 入口の 1 回だけ
    assertThat(behavior.calls()).isEqualTo(1);
  }

  @Test
  void 委譲の権限は_ドメインとユースケースの名前を受ける() {
    List<String> asked = new ArrayList<>();
    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(0)
            .set(
                new ScenarioDelegate<>() {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to,
                      Actor actor,
                      Scenario<Countdown, ResponseDirective> scenario) {
                    return scenario.just(new Countdown.システムは数え終わったことを伝える());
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
  void 入口のコースが違うと_シーンが無い() {
    var result = runEntry(new SampleActor.SignedIn(ME), accountId -> MINE, "alternatives", ENTRY);

    assertThat(reasonOf(result)).isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 委譲の入口の既定は_どの名前もシーンが無い() {
    var result =
        countdownEntry(1)
            .set((to, actor, scenario) -> scenario.just(new Countdown.システムは数え終わったことを伝える()))
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(((FailureReason.NoSuchScene) reason).error().where())
        .isEqualTo("sample.countdown.endpoints.basics.システムは数を減らす");
  }

  @Test
  void フロントのシーンに着くと_ここでは動かない() {
    var result =
        R.messaging
            .listConversations
            .basics
            .ユーザは会話の一覧を開く()
            .set(listing(accountId -> MINE))
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotRunHere.class);
    assertThat(((FailureReason.NotRunHere) reason).error().where())
        .isEqualTo("messaging.listConversations.basics.ユーザは会話の一覧を開く");
    var failure = (InteractResult.Failure<ListConversations, ResponseDirective>) result;
    assertThat(failure.failedSceneContext())
        .contains(Context.just(new ListConversations.ユーザは会話の一覧を開く()));
  }

  @Test
  void 骨組みのまま入口から_まだ書いていない() {
    var result =
        listingEntry("basics", ENTRY)
            .set(new ListConversationsSkeleton())
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.endpoints.basics." + ENTRY);
    assertThat(result.performedScenario()).isEmpty();
  }

  @Test
  void 骨組みのままシーンから_まだ書いていない() {
    var result =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListConversationsSkeleton())
            .interactedBy(new SampleActor.SignedIn(ME));

    var reason = reasonOf(result);
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.basics." + ENTRY);
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new ListConversations.システムは参加している会話の一覧を取得する(ME));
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
        .contains(Context.just(new ListConversations.システムは参加している会話の一覧を取得する(ME)));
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
        R.sample
            .countdown
            .basics
            .システムは数を減らす(1)
            .set((to, actor, scenario) -> null)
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
                      Context<Countdown, ResponseDirective> to,
                      Actor actor,
                      Scenario<Countdown, ResponseDirective> scenario) {
                    throw new AssertionError("呼ばれない");
                  }

                  @Override
                  public Context<Countdown, ResponseDirective> validateEntry(
                      Actor actor,
                      String course,
                      String sceneName,
                      RawValues raw,
                      Scenario<Countdown, ResponseDirective> scenario) {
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
   * 書き留める、数を数える委譲。入口と次は、見本の {@link CountdownBehavior} に回す。委譲の権限と、行き先と、入口の返り値は、試験ごとに決める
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
        Context<Countdown, ResponseDirective> to,
        Actor actor,
        Scenario<Countdown, ResponseDirective> scenario)
        throws Exception {
      calls.add("next");
      return super.next(to, actor, scenario);
    }

    @Override
    public Context<Countdown, ResponseDirective> validateEntry(
        Actor actor,
        String course,
        String sceneName,
        RawValues raw,
        Scenario<Countdown, ResponseDirective> scenario)
        throws Exception {
      calls.add("entry");
      entryActors.add(actor);
      if (throwsFromEntry != null) {
        throw throwsFromEntry;
      }
      return entryReturns != null
          ? entryReturns
          : super.validateEntry(actor, course, sceneName, raw, scenario);
    }

    @Override
    public boolean authorize(
        Actor actor, String domain, String usecase, String course, String sceneName) {
      calls.add("authorize " + domain + "." + usecase + "." + course + "/" + sceneName);
      return authorizeReturns;
    }

    @Override
    public Context<Countdown, ResponseDirective> unauthorized(
        Actor actor,
        String course,
        String sceneName,
        Scenario<Countdown, ResponseDirective> scenario)
        throws Exception {
      calls.add("unauthorized " + course + "/" + sceneName);
      if (throwsFromUnauthorized != null) {
        throw throwsFromUnauthorized;
      }
      return unauthorizedReturns;
    }

    @Override
    public void complete(InteractResult<Countdown, ResponseDirective> result) {
      calls.add("complete");
    }
  }

  private static final String COUNT = "システムは数を減らす";
  private static final Context<Countdown, ResponseDirective> COUNTED =
      Context.just(new Countdown.システムは数え終わったことを伝える());

  /** 表を変えて、入口から、数を数える */
  private Usecase<Countdown, ResponseDirective> countdownEntry(Authorizer table, long count) {
    return new Entries(table)
        .countdown.usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", count)));
  }

  /** 表を変えて、シーンから、数を数える */
  private Usecase<Countdown, ResponseDirective> countdownFrom(Authorizer table, Countdown scene) {
    return new Entries(table).countdown.startingWith(scene);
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
    probe.entryReturns = Context.just(new Countdown.不吉な数の場合_システムは数えるのをやめる(1));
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
            new Countdown.不吉な数の場合_システムは数えるのをやめる(13), new ResponseDirective.responseWith(409));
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
            countdownFrom(table(false), new Countdown.システムは数え終わったことを伝える()).set(probe),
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
    SampleActorKind kind = guest.kind();
    assertThat(kind).isEqualTo(SampleActorKind.GUEST);
  }

  @Test
  void 入口のメソッドは_最初にアクターを受ける() {
    for (Class<?> type :
        List.of(ScenarioDelegate.class, ScenarioDelegateWrapper.class, Scenario.class)) {
      var validateEntries =
          java.util.Arrays.stream(type.getDeclaredMethods())
              .filter(method -> method.getName().equals("validateEntry"))
              .toList();
      assertThat(validateEntries).as(type.getSimpleName()).hasSize(1);
      assertThat(validateEntries.getFirst().getParameterTypes())
          .as(type.getSimpleName())
          .startsWith(Actor.class, String.class, String.class, RawValues.class);
      // 前の名前（アクターを受けた entry）は、残っていない
      assertThat(type.getDeclaredMethods())
          .extracting(java.lang.reflect.Method::getName)
          .as(type.getSimpleName())
          .doesNotContain("entry");
    }
  }

  @Test
  void シーンから始めると_表と委譲の権限と行き先には_そのシーンのコースと名前が渡る() {
    var probe = new Probe();
    probe.authorizeReturns = false;

    runOnce(
        countdownFrom(table(true), new Countdown.不吉な数の場合_システムは数えるのをやめる(13)).set(probe),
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
            new Entries(table(false))
                .countdown
                .usecaseFrom("basics", "無い", RawValues.empty())
                .set(probe),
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
            new Entries(table(false))
                .countdown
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
        runOnce(
            countdownEntry(table(false), 1)
                .set(
                    new ScenarioDelegate<>() {
                      @Override
                      public Context<Countdown, ResponseDirective> next(
                          Context<Countdown, ResponseDirective> to,
                          Actor actor,
                          Scenario<Countdown, ResponseDirective> scenario) {
                        throw new AssertionError("呼ばれない");
                      }

                      @Override
                      public Context<Countdown, ResponseDirective> validateEntry(
                          Actor actor,
                          String course,
                          String sceneName,
                          RawValues raw,
                          Scenario<Countdown, ResponseDirective> scenario) {
                        return null;
                      }

                      @Override
                      public boolean authorize(
                          Actor actor,
                          String domain,
                          String usecase,
                          String course,
                          String sceneName) {
                        throw new AssertionError("呼ばれない");
                      }
                    }),
            new SampleActor.Nobody());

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
        .containsExactly(Context.just(new Countdown.システムは数を減らす(2)), COUNTED);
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
            new Countdown.システムは数え終わったことを伝える(), new ResponseDirective.responseWith(401));
    probe.unauthorizedReturns = goal;

    var result =
        runOnce(
            countdownFrom(table(true), new Countdown.システムは数を減らす(5)).set(probe),
            new SampleActor.SignedIn(ME));

    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThat(success.unauthorized()).isTrue();
    assertThat(success.performedScenario())
        .containsExactly(Context.just(new Countdown.システムは数を減らす(5)), goal);
    assertThat(calls).filteredOn("complete"::equals).hasSize(1);
    assertThat(calls).doesNotContain("next");
  }

  @Test
  void 行き先がnullなら_NotAuthorizedで_並びは始めのシーンだけ_completeは1回() {
    var probe = new Probe();

    var result = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario())
        .containsExactly(Context.just(new Countdown.システムは数を減らす(2)));
    assertThat(calls).filteredOn("complete"::equals).hasSize(1);
  }

  @Test
  void 行き先がgoalsでないシーンなら_指示が付いていても_NotAuthorized() {
    var probe = new Probe();

    probe.unauthorizedReturns = Context.just(new Countdown.システムは数を減らす(0));
    var basics = runOnce(countdownEntry(table(false), 2).set(probe), new SampleActor.Nobody());
    assertThat(reasonOf(basics)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(basics.performedScenario())
        .containsExactly(Context.just(new Countdown.システムは数を減らす(2)));

    probe.unauthorizedReturns =
        Context.withDirective(
            new Countdown.不吉な数の場合_システムは数えるのをやめる(2), new ResponseDirective.responseWith(401));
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
        .containsExactly(Context.just(new Countdown.システムは数を減らす(2)));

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
  void 包んだ委譲でも_中の行き先が使われる() {
    var probe = new Probe();
    probe.unauthorizedReturns = COUNTED;
    var wrapped = new ScenarioDelegateWrapper<Countdown, ResponseDirective>(probe) {};

    var result = runOnce(countdownEntry(table(false), 2).set(wrapped), new SampleActor.Nobody());

    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
    assertThat(result.performedScenario().getLast()).isSameAs(COUNTED);
  }

  @Test
  void Scenarioを継いだクラスが_権限と行き先を上書きできる() {
    List<String> asked = new ArrayList<>();
    var robustive =
        new Robustive() {
          final UsecaseFactory<Countdown, ResponseDirective> countdown =
              register(
                  "sample",
                  "countdown",
                  (domain, usecase, id) ->
                      new Scenario<Countdown, ResponseDirective>(domain, usecase, id) {
                        @Override
                        public boolean authorize(Actor actor, String course, String sceneName) {
                          asked.add("authorize " + course + "/" + sceneName);
                          return false;
                        }

                        @Override
                        public Context<Countdown, ResponseDirective> unauthorized(
                            Actor actor, String course, String sceneName) {
                          asked.add("unauthorized " + course + "/" + sceneName);
                          return COUNTED;
                        }
                      },
                  (actor, course, sceneName) -> true);
        };

    var result =
        robustive
            .countdown
            .startingWith(new Countdown.システムは数を減らす(3))
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
    assertThat(asked).containsExactly("authorize basics/" + COUNT, "unauthorized basics/" + COUNT);
  }

  @Test
  void 権限が無く行き先へ進むときも_入口の1歩だけを上限の回数に数える() {
    var probe = new Probe();
    probe.unauthorizedReturns = COUNTED;
    var limited =
        new Robustive(1, InstantSource.system()) {
          final UsecaseFactory<Countdown, ResponseDirective> countdown =
              register("sample", "countdown", Scenario::new, (actor, course, sceneName) -> false);
        };

    var result =
        limited
            .countdown
            .usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", 2)))
            .set(probe)
            .interactedBy(new SampleActor.Nobody());

    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
  }

  // ---- 委譲が無いとき

  @Test
  void 委譲が無いと_次へ進むと_IllegalStateExceptionで失敗する() {
    var result =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .interactedBy(new SampleActor.SignedIn(ME));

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
        new Entries((actor, course, sceneName) -> true)
            .listConversations
            .startingWith(new ListConversations.サインインしていない場合_システムはサインインを求める())
            .interactedBy(new SampleActor.Nobody());

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isFalse();
  }

  @Test
  void 委譲が無くても_表が断れば断る() {
    var result =
        R.messaging
            .listConversations
            .goals
            .サインインしていない場合_システムはサインインを求める()
            .interactedBy(new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
  }

  // ---- 振る舞いの持たせ方

  @Test
  void setは_自分を返し_Scenarioの委譲を置き換える() {
    var usecase = R.sample.countdown.basics.システムは数を減らす(1);
    var behavior = new CountdownBehavior();

    assertThat(usecase.set(behavior)).isSameAs(usecase);
    assertThat(usecase.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThat(behavior.calls()).isEqualTo(2);
  }

  @Test
  void Scenarioを継いだクラスの振る舞いより_あとからsetしたものが勝つ() {
    var held = new CountdownBehavior();
    var given = new CountdownBehavior();
    var R =
        new R(
            Requirements.plain()
                .withSample(sample -> sample.withCountdown(recordingCountdown(held))));

    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(2)
            .set(given)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(given.calls()).isEqualTo(3);
    assertThat(held.calls()).isZero();
  }

  @Test
  void あとからsetしたものが勝つ_2回setしたとき() {
    var first = new CountdownBehavior();
    var second = new CountdownBehavior();

    R.sample
        .countdown
        .basics
        .システムは数を減らす(1)
        .set(first)
        .set(second)
        .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(first.calls()).isZero();
    assertThat(second.calls()).isEqualTo(2);
  }

  // ---- 呼ぶたびに、新しい Scenario と id

  @Test
  void Requirementsで1つのドメインの作り方を変えても_ほかのドメインのユースケースは変わらない() {
    List<String> madeBy = new ArrayList<>();
    ScenarioFactory<ListConversations, ResponseDirective> listing =
        (domain, usecase, id) -> {
          madeBy.add("listing");
          return new Scenario<>(domain, usecase, id);
        };
    ScenarioFactory<Countdown, ResponseDirective> before =
        (domain, usecase, id) -> {
          madeBy.add("before");
          return new Scenario<>(domain, usecase, id);
        };
    ScenarioFactory<Countdown, ResponseDirective> after =
        (domain, usecase, id) -> {
          madeBy.add("after");
          return new Scenario<>(domain, usecase, id);
        };
    var base =
        Requirements.plain()
            .withMessaging(messaging -> messaging.withListConversations(listing))
            .withSample(sample -> sample.withCountdown(before));

    var changed = base.withSample(sample -> sample.withCountdown(after));

    assertThat(changed.messaging()).isSameAs(base.messaging());
    assertThat(changed.messaging().listConversations()).isSameAs(listing);
    assertThat(changed.sample().countdown()).isSameAs(after);
    assertThat(base.sample().countdown()).isSameAs(before);

    var R = new R(changed);
    R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(ME);
    R.sample.countdown.basics.システムは数を減らす(1);
    assertThat(madeBy).containsExactly("listing", "after");
  }

  @Test
  void シーンを呼ぶたびに_新しいScenarioを作る() {
    List<Scenario<Countdown, ResponseDirective>> made = new ArrayList<>();
    var R =
        new R(
            Requirements.plain()
                .withSample(sample ->
                    sample.withCountdown((domain, usecase, id) -> {
                      var scenario =
                          new Scenario<Countdown, ResponseDirective>(domain, usecase, id);
                      made.add(scenario);
                      return scenario;
                    })));

    var first = R.sample.countdown.basics.システムは数を減らす(1);
    var second = R.sample.countdown.basics.システムは数を減らす(1);

    assertThat(made).hasSize(2);
    assertThat(made.get(0)).isNotSameAs(made.get(1));
    assertThat(made.get(0).id()).isEqualTo(first.id());
    assertThat(made.get(1).id()).isEqualTo(second.id());
    assertThat(made.get(0).domain()).isEqualTo("sample");
    assertThat(made.get(0).usecase()).isEqualTo("countdown");

    // 1 つ目にだけ渡した振る舞いは、2 つ目には効かない
    first.set(new CountdownBehavior());
    assertThat(first.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThat(reasonOf(second.interactedBy(new SampleActor.SignedIn(ME))))
        .isInstanceOf(FailureReason.BehaviorThrew.class);
  }

  @Test
  void 入口から作るたびにも_新しいScenarioを作る() {
    var first = countdownEntry(1);
    var second = countdownEntry(1);

    first.set(new CountdownBehavior());
    assertThat(first.interactedBy(new SampleActor.SignedIn(ME)))
        .isInstanceOf(InteractResult.Success.class);
    assertThat(reasonOf(second.interactedBy(new SampleActor.SignedIn(ME))))
        .isInstanceOf(FailureReason.BehaviorThrew.class);
  }

  @Test
  void 呼ぶたびに_idが違い_空でない() {
    var first = R.sample.countdown.basics.システムは数を減らす(1);
    var second = R.sample.countdown.basics.システムは数を減らす(1);

    assertThat(first.id()).isNotBlank();
    assertThat(second.id()).isNotBlank();
    assertThat(first.id()).isNotEqualTo(second.id());
    assertThat(first.set(new CountdownBehavior()).interactedBy(new SampleActor.SignedIn(ME)).id())
        .isEqualTo(first.id());
  }

  @Test
  void withIdは_idを変えた写しを返し_もとは変わらない() {
    var original = R.sample.countdown.basics.システムは数を減らす(1).set(new CountdownBehavior());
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

  @Test
  void withIdは_Scenarioを作り直す() {
    List<String> ids = new ArrayList<>();
    var R =
        new R(
            Requirements.plain()
                .withSample(sample ->
                    sample.withCountdown((domain, usecase, id) -> {
                      ids.add(id);
                      return new Scenario<>(domain, usecase, id);
                    })));
    var original = R.sample.countdown.basics.システムは数を減らす(1);

    original.withId("given-id");

    assertThat(ids).containsExactly(original.id(), "given-id");
  }

  // ---- 名前と場所

  @Test
  void シーンから作ったUsecaseの名前() {
    var usecase = R.messaging.listConversations.basics.ユーザは会話の一覧を開く();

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
    var usecase = R.messaging.listConversations.basics.ユーザは会話の一覧を開く();
    var scene = new ListConversations.ユーザは会話の一覧を開く();

    assertThat(usecase.pathOf(scene)).isEqualTo("messaging.listConversations.basics.ユーザは会話の一覧を開く");
    assertThat(Usecase.pathOf("messaging", "listConversations", scene))
        .isEqualTo(usecase.pathOf(scene));
    assertThat(usecase.entryPathOf("basics", "x"))
        .isEqualTo("messaging.listConversations.endpoints.basics.x");
    assertThat(Usecase.entryPathOf("messaging", "listConversations", "basics", "x"))
        .isEqualTo(usecase.entryPathOf("basics", "x"));
  }

  // ---- 上限と時計

  @Test
  void 上限を越えると_止まる() {
    var behavior = new CountdownBehavior();
    var R = new R(Requirements.plain(), 5, InstantSource.system());

    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(-1)
            .set(behavior)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(5));
    assertThat(behavior.calls()).isEqualTo(5);
    assertThat(result.performedScenario()).hasSize(6);
  }

  @Test
  void 入口も_上限の回数に入る() {
    var behavior = new CountdownBehavior();
    var limited =
        new Robustive(1, InstantSource.system()) {
          final UsecaseFactory<Countdown, ResponseDirective> countdown =
              register("sample", "countdown", Scenario::new, new SampleAuthorizer());
        };

    var result =
        limited
            .countdown
            .usecaseFrom("basics", "システムは数を減らす", RawValues.of(Map.of("count", 2)))
            .set(behavior)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.StepLimitExceeded(1));
    assertThat(behavior.calls()).isEqualTo(1);
  }

  @Test
  void 既定の上限で_回り続けずに止まる() {
    var behavior = new CountdownBehavior();
    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(-1)
            .set(behavior)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(reasonOf(result))
        .isEqualTo(new FailureReason.StepLimitExceeded(Robustive.DEFAULT_STEP_LIMIT));
    assertThat(behavior.calls()).isEqualTo(Robustive.DEFAULT_STEP_LIMIT);
  }

  @Test
  void 上限は1以上() {
    assertThatThrownBy(() -> new R(Requirements.plain(), 0, InstantSource.system()))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 始めた時刻と終えた時刻は_渡した時計で読む() {
    var at = Instant.parse("2026-12-12T00:00:00.000Z");
    var R = new R(Requirements.plain(), 10, InstantSource.fixed(at));

    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(0)
            .set(new CountdownBehavior())
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result.startAt()).isEqualTo(at);
    assertThat(result.endAt()).isEqualTo(at);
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
    results.add(runOnce(listingEntry("basics", ENTRY).set(listing(a -> MINE)), signedIn));
    results.add(
        runOnce(listingEntry("basics", ENTRY).set(listing(a -> MINE)), new SampleActor.Guest(ME)));
    results.add(runOnce(listingEntry("basics", "無い").set(listing(a -> MINE)), signedIn));
    results.add(
        runOnce(
            R.messaging.listConversations.basics.ユーザは会話の一覧を開く().set(listing(a -> MINE)), signedIn));
    results.add(
        runOnce(listingEntry("basics", ENTRY).set(new ListConversationsSkeleton()), signedIn));
    results.add(
        runOnce(
            listingEntry("basics", ENTRY)
                .set(
                    listing(a -> {
                      throw new IOException();
                    })),
            signedIn));
    results.add(
        runOnce(
            new R(recordingRequirements(), 2, InstantSource.system())
                .sample
                .countdown
                .basics
                .システムは数を減らす(-1)
                .set(new CountdownBehavior()),
            signedIn));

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
            R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(ME).set(listing(a -> MINE)),
            new SampleActor.Nobody());

    assertThat(reasonOf(result)).isEqualTo(new FailureReason.NotAuthorized());
    assertThat(completed).hasSize(1);
  }

  @Test
  void 委譲のcompleteが_ちょうど1回呼ばれる() {
    var calls = new AtomicInteger();
    List<InteractResult<Countdown, ResponseDirective>> received = new ArrayList<>();
    var delegate =
        new ScenarioDelegate<Countdown, ResponseDirective>() {
          @Override
          public Context<Countdown, ResponseDirective> next(
              Context<Countdown, ResponseDirective> to,
              Actor actor,
              Scenario<Countdown, ResponseDirective> scenario) {
            return scenario.just(new Countdown.システムは数え終わったことを伝える());
          }

          @Override
          public void complete(InteractResult<Countdown, ResponseDirective> result) {
            calls.incrementAndGet();
            received.add(result);
          }
        };

    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(1)
            .set(delegate)
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(calls).hasValue(1);
    assertThat(received.getFirst()).isSameAs(result);
  }

  @Test
  void completeが投げると_そのまま出て_2回目は呼ばない() {
    var calls = new AtomicInteger();
    var thrown = new IllegalStateException("ログに書けない");
    var R =
        new R(
            Requirements.plain()
                .withSample(sample ->
                    sample.withCountdown((domain, usecase, id) ->
                        new Scenario<>(domain, usecase, id) {
                          @Override
                          public void complete(InteractResult<Countdown, ResponseDirective> r) {
                            calls.incrementAndGet();
                            throw thrown;
                          }
                        })));
    var usecase = R.sample.countdown.basics.システムは数を減らす(1).set(new CountdownBehavior());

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
        R.sample
            .countdown
            .basics
            .システムは数を減らす(1)
            .set((to, actor, scenario) -> {
              throw boom;
            });

    assertThatThrownBy(() -> usecase.interactedBy(new SampleActor.SignedIn(ME))).isSameAs(boom);
    assertThat(completed).isEmpty();
  }

  // ---- スレッド

  @Test
  void どのスレッドから_同時に呼んでもよい() throws Exception {
    var tasks = 32;
    try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
      List<Future<InteractResult<Countdown, ResponseDirective>>> futures = new ArrayList<>();
      List<String> ids = new ArrayList<>();
      for (int i = 0; i < tasks; i++) {
        long count = i % 13;
        var usecase = R.sample.countdown.basics.システムは数を減らす(count).set(new CountdownBehavior());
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
    var result = runEntry(new SampleActor.Nobody(), accountId -> MINE, "basics", ENTRY);

    assertThat(statusOf(result)).isEqualTo(401);
  }

  /** 利用側（プロダクト）の Usecase API での状態の番号の対応（FailureReason の表）を、default なしの switch で書いた見本 */
  private static int statusOf(InteractResult<ListConversations, ResponseDirective> result) {
    return switch (result) {
      case InteractResult.Success<ListConversations, ResponseDirective> success ->
          success.lastSceneContext().directive()
                  instanceof ResponseDirective.responseWith(int statusCode)
              ? statusCode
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
}
