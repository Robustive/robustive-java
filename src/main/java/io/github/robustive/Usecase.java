package io.github.robustive;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code R.ドメイン.ユースケース.コース.シーン(値)} が返す、1 回分のユースケース（Robustive-ts の {@code Usecase}。実体は {@code
 * UsecaseImple}）。{@link #interactedBy} で流す。
 *
 * <p>作るのは、{@link Robustive.UsecaseFactory#startingWith}（シーンから）と、{@link Robustive.UsecaseFactory#usecaseFrom}
 * （コースとシーンの名前と生の値から。入口から。型の付いた {@code Usecase<S, D>} が返る）だけ。ドメインとユースケースの名前（文字）から引くのは、
 * 生成物の {@code R} の {@code usecaseFrom(…, R.Delegates)} で、中で {@link Robustive.UsecaseFactory#usecaseFrom} を呼ぶ。作るたびに、新しい id（{@link UUID}）と、新しい {@link Scenario} を持つ。決まった id で流すときは {@link #withId}。
 *
 * <p>{@link #interactedBy} は、いつも、始めのシーン（か入口）から流す。1 つを 2 回流してもよい（実行の状態を、持ち越さない）。
 *
 * <p><b>Robustive-ts と変えている所</b>:
 *
 * <ul>
 *   <li>{@link #interactedBy} は、止めて待つ形（同期）。結果を、そのまま返す。呼び手を止めたくないときは、{@link #interactedByAsync}
 *       （仮想スレッド）。振る舞いを、非同期の型に染めないため。
 *   <li>権限が無く、行き先（{@link ScenarioDelegate#unauthorized}）も無いときは、投げずに、失敗の結果（{@link
 *       FailureReason.NotAuthorized}）を返し、{@link Scenario#complete} を呼ぶ（Robustive-ts は {@code
 *       ActorNotAuthorizedToInteractIn} を投げ、{@code complete} を呼ばない）。失敗の扱いを 1 か所にし、断ったことを、ログに残すため。
 *   <li>権限の表とアクターの種別は、ライブラリが持たない。生成物が、表を引く関数（{@link Authorizer}）を {@link Robustive#register}
 *       に渡す（Robustive-ts 1.5.0 は、シナリオの {@code static authorizations} と、アクターの {@code kind} を、ライブラリが引く）。
 *   <li>入口から始められる（{@link Robustive.UsecaseFactory#usecaseFrom}）。外から来た、型の付いていない値を、シーンの record に入れられないため。
 *       入口から始めたときは、入口（{@link ScenarioDelegate#validateEntry}）を、権限の確かめより先に呼ぶ（値を確かめる前に、始めのシーンの record を
 *       作れないため）。入口が失敗したら、権限を確かめずに、その失敗を返す。入口が終わりのシーン（値の理由のゴールか、指示つき）を返したら、
 *       権限を確かめずに、ふつうの成功で終える（権限で断った印は付かない）。Robustive-ts には入口が無く、権限の確かめが先。
 *   <li>振る舞いを呼ぶ回数に、上限がある（{@link Robustive#DEFAULT_STEP_LIMIT}。変えられる）。回り続けないための止め。
 *   <li>{@link #set} は、自分を返す（つなげて書くため）。
 *   <li>Robustive-ts の {@code progress}（1 歩ずつ進める）と {@code currentContext}、{@code interactedBy} の {@code
 *       recursiveWrapper} は、置いていない（トランザクションは、振る舞いの中で開く）。
 * </ul>
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public final class Usecase<S extends Scenes, D> {

  private final Robustive.UsecaseFactory<S, D> usecaseFactory;
  private final String id;
  private final Scenario<S, D> scenario;

  /** シーンから始めるときの、始めのシーン。入口から始めるときは {@code null} */
  private final S initialScene;

  private final String course;
  private final String sceneName;

  /** 入口から始めるときの、生の値。シーンから始めるときは {@code null} */
  private final RawValues raw;

  /** {@link #set} で渡した委譲（{@link #withId} で、写しに引き継ぐ）。渡していなければ {@code null} */
  private ScenarioDelegate<S, D> setDelegate;

  private Usecase(
      Robustive.UsecaseFactory<S, D> usecaseFactory,
      String id,
      S initialScene,
      String course,
      String sceneName,
      RawValues raw) {
    this.usecaseFactory = usecaseFactory;
    this.id = Objects.requireNonNull(id, "id");
    this.initialScene = initialScene;
    this.course = course;
    this.sceneName = sceneName;
    this.raw = raw;
    this.scenario =
        Objects.requireNonNull(
            usecaseFactory
                .scenarioFactory()
                .create(usecaseFactory.domain(), usecaseFactory.usecase(), id),
            "ScenarioFactory が null を返した");
  }

  /** シーンから始める */
  static <S extends Scenes, D> Usecase<S, D> startingWith(
      Robustive.UsecaseFactory<S, D> usecaseFactory, S scene) {
    Objects.requireNonNull(scene, "scene");
    return new Usecase<>(
        usecaseFactory, newId(), scene, Scenes.courseOf(scene).name(), Scenes.nameOf(scene), null);
  }

  /** 入口から始める */
  static <S extends Scenes, D> Usecase<S, D> fromEntry(
      Robustive.UsecaseFactory<S, D> usecaseFactory,
      String course,
      String sceneName,
      RawValues raw) {
    return new Usecase<>(
        usecaseFactory,
        newId(),
        null,
        Objects.requireNonNull(course, "course"),
        Objects.requireNonNull(sceneName, "sceneName"),
        Objects.requireNonNull(raw, "raw"));
  }

  private static String newId() {
    return UUID.randomUUID().toString();
  }

  /** 実行の id（Robustive-ts の {@code Usecase.id}） */
  public String id() {
    return id;
  }

  /** ドメインの名前（Robustive-ts の {@code Usecase.domain}） */
  public String domain() {
    return usecaseFactory.domain();
  }

  /** ユースケースの名前（Robustive-ts の {@code Usecase.name}） */
  public String name() {
    return usecaseFactory.usecase();
  }

  /** 始めのコースの名前（Robustive-ts の {@code Usecase.course}）。入口からなら、外から来たまま（確かめていない） */
  public String course() {
    return course;
  }

  /** 始めのシーンの名前（Robustive-ts の {@code Usecase.scene}）。入口からなら、外から来たまま（確かめていない） */
  public String scene() {
    return sceneName;
  }

  /** 入口から始めるか */
  public boolean startsFromEntry() {
    return initialScene == null;
  }

  /**
   * id を変えた写し。{@link Scenario} も、登録した作り方で作り直す。{@link #set} で渡した委譲は、写しにも渡す。もとの {@code Usecase}
   * は、変わらない。
   */
  public Usecase<S, D> withId(String id) {
    Usecase<S, D> copy = new Usecase<>(usecaseFactory, id, initialScene, course, sceneName, raw);
    if (setDelegate != null) {
      copy.set(setDelegate);
    }
    return copy;
  }

  /**
   * 振る舞いを渡す（Robustive-ts の {@code Usecase.set}）。{@link Scenario#setDelegate} と同じ（{@link Scenario}
   * を継いだクラスが渡したものより、あとから渡したこちらが勝つ）。つなげて書けるように、自分を返す。
   */
  public Usecase<S, D> set(ScenarioDelegate<S, D> delegate) {
    this.setDelegate = Objects.requireNonNull(delegate, "delegate");
    scenario.setDelegate(delegate);
    return this;
  }

  /**
   * シナリオを、ゴールか、指示のあるコンテキストまで流す（Robustive-ts の {@code Usecase.interactedBy}）。呼んだスレッドで、振る舞いを
   * 順に呼び、終わってから返る。
   *
   * <ol>
   *   <li>始めのシーン（X）を決める。シーンから始めるときは、そのシーン。入口から始めるときは、最初の 1 歩で {@link
   *       Scenario#validateEntry} を呼び、返ったもの（<b>権限の確かめより先</b>。だれに対しても呼ぶ）。入口が失敗したら（{@link
   *       SceneNotFound}、投げた、{@code null} を返した）、権限を確かめずに、その失敗で終える（通った並びは空）。入口が終わりのシーン
   *       （{@link Context#isTerminal()}: ゴールか、指示つき）を返したら、権限を確かめずに（{@link Authorizer}、{@link
   *       Scenario#authorize}、{@link Scenario#unauthorized} を呼ばずに）、ふつうの成功（{@link
   *       InteractResult.Success#unauthorized()} が {@code false}）で終える（通った並びは、そのシーンだけ）。シーンから始めたときは、
   *       始めのシーンが終わりのシーンでも、権限を確かめる。
   *   <li>{@link Robustive#register} に渡した {@link Authorizer#canAuthorize} と、{@link Scenario#authorize} の AND を取る
   *       （{@link Authorizer} が {@code false} なら、{@link Scenario#authorize} は呼ばない）。渡すコースとシーンの名前は、{@link
   *       #course()} と {@link #scene()}（入口から始めたときは、外から来たまま。入口が返したシーンの名前ではない）。
   *   <li>通らなければ、{@link Scenario#unauthorized} を呼ぶ。goals のシーン（{@link Scenes#courseOf} が {@link Course#goals}）の
   *       コンテキストが返れば、成功（{@link InteractResult.Success#unauthorized()} が {@code true}）で、通った並びは {@code [X,
   *       返ったもの]}。{@code null} か、goals でないシーンなら、{@link FailureReason.NotAuthorized} で、通った並びは {@code [X]}。
   *       どちらも、{@link Scenario#next} は呼ばない。
   *   <li>通れば、X から、コンテキストが止まる（{@link Context#isTerminal()}: goals か、指示がある）まで、{@link Scenario#next} を呼ぶ。
   *   <li>振る舞いを呼んだ回数（入口を含む。{@link Scenario#unauthorized} は含まない）が上限に着いても止まらなければ、{@link
   *       FailureReason.StepLimitExceeded}。
   *   <li>結果を作り、{@link Scenario#complete} を、ちょうど 1 回呼んでから、返す。
   * </ol>
   *
   * <p>振る舞い（入口、{@link Scenario#unauthorized}、{@link Authorizer} を含む）が投げた {@link Exception} は、種類に分けて {@link InteractResult.Failure} にする（{@link SceneNotFound}、{@link
   * ShouldNotRunHere}、{@link NotImplementedYet} は、それぞれの種類。ほかは {@link FailureReason.BehaviorThrew}。もとの例外を持つ）。
   * {@link InterruptedException} は、スレッドの割り込みの印を立て直してから、{@link FailureReason.BehaviorThrew} にする。{@link
   * Error}（メモリが尽きた、など）は、捕まえない（そのまま出る。{@link Scenario#complete} は、呼ばない）。{@link Scenario#complete}
   * が投げたときは、そのまま出る（結果は返らない）。
   *
   * @param actor 流すアクター
   * @return 結果。失敗も、投げずに返す
   */
  public InteractResult<S, D> interactedBy(Actor actor) {
    Objects.requireNonNull(actor, "actor");
    InstantSource clock = usecaseFactory.clock();
    Instant startAt = clock.instant();
    long began = System.nanoTime();
    List<Context<S, D>> performed = new ArrayList<>();
    Walked walked = walk(actor, performed);
    Duration elapsed = Duration.ofNanos(System.nanoTime() - began);
    Instant endAt = clock.instant();

    InteractResult<S, D> result =
        walked.failure() == null
            ? new InteractResult.Success<>(
                id,
                domain(),
                name(),
                actor,
                performed,
                startAt,
                endAt,
                elapsed,
                walked.unauthorized())
            : new InteractResult.Failure<>(
                id, domain(), name(), actor, performed, startAt, endAt, elapsed, walked.failure());
    scenario.complete(result);
    return result;
  }

  /**
   * {@link #interactedBy} を、新しい仮想スレッド（{@link Thread#ofVirtual()}）の中で呼ぶ。すぐに戻る。結果で、返した {@link
   * CompletableFuture} を完了する。{@link #interactedBy} から例外か {@link Error} が出たときは、その例外で完了する。
   *
   * <p>Robustive-ts に当たる口は無い（Robustive-ts の {@code interactedBy} は、はじめから {@code Promise} を返す）。<b>Robustive-ts
   * と変えている所</b>: 振る舞いは、同期のまま書き、非同期にするのは、ここだけ（振る舞いの側に、非同期の型を入れない）。呼んだスレッドに
   * 結び付いたもの（開いているトランザクション、ログの文脈）は、引き継がない。トランザクションは、振る舞いの中で開く。
   *
   * @param actor 流すアクター
   * @return 結果で完了する {@link CompletableFuture}
   */
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(Actor actor) {
    Objects.requireNonNull(actor, "actor");
    CompletableFuture<InteractResult<S, D>> future = new CompletableFuture<>();
    Thread.ofVirtual()
        .name("robustive-" + this + "-" + id)
        .start(() -> {
          try {
            future.complete(interactedBy(actor));
          } catch (Throwable thrown) {
            future.completeExceptionally(thrown);
          }
        });
    return future;
  }

  /**
   * {@link #walk} の結果。
   *
   * @param failure 成功なら {@code null}、失敗なら、その種類
   * @param unauthorized 権限が無く、{@link Scenario#unauthorized} が返した goal で終えたか
   */
  private record Walked(FailureReason failure, boolean unauthorized) {

    static final Walked SUCCEEDED = new Walked(null, false);
    static final Walked SUCCEEDED_UNAUTHORIZED = new Walked(null, true);

    static Walked failed(FailureReason failure) {
      return new Walked(failure, false);
    }
  }

  /** 流して、通ったコンテキストを {@code performed} に足す */
  private Walked walk(Actor actor, List<Context<S, D>> performed) {
    int stepLimit = usecaseFactory.stepLimit();
    try {
      int steps = 0;
      Context<S, D> current;
      if (initialScene != null) {
        current = Context.just(initialScene);
      } else {
        steps++;
        current =
            returned(
                scenario.validateEntry(actor, course, sceneName, raw),
                entryPathOf(course, sceneName));
      }
      performed.add(current);
      // 入口が返した終わりのシーン（始めのシーンを作れなかった答え）は、権限を確かめずに、そのシーンで終える（D-26、D-27）
      if (initialScene == null && current.isTerminal()) {
        return Walked.SUCCEEDED;
      }
      if (!isAuthorized(actor)) {
        Context<S, D> goal = scenario.unauthorized(actor, course, sceneName);
        if (goal == null || Scenes.courseOf(goal.scene()) != Course.goals) {
          return Walked.failed(new FailureReason.NotAuthorized());
        }
        performed.add(goal);
        return Walked.SUCCEEDED_UNAUTHORIZED;
      }
      while (!current.isTerminal()) {
        if (steps >= stepLimit) {
          return Walked.failed(new FailureReason.StepLimitExceeded(stepLimit));
        }
        steps++;
        current = returned(scenario.next(current, actor), pathOf(current.scene()));
        performed.add(current);
      }
      return Walked.SUCCEEDED;
    } catch (SceneNotFound error) {
      return Walked.failed(new FailureReason.NoSuchScene(error));
    } catch (ShouldNotRunHere error) {
      return Walked.failed(new FailureReason.NotRunHere(error));
    } catch (NotImplementedYet error) {
      return Walked.failed(new FailureReason.NotImplementedYet(error));
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      return Walked.failed(new FailureReason.BehaviorThrew(error));
    } catch (Exception error) {
      return Walked.failed(new FailureReason.BehaviorThrew(error));
    }
  }

  /**
   * 登録した {@link Authorizer} と、{@link Scenario#authorize} の AND。{@link Authorizer} が {@code false} なら、{@link
   * Scenario#authorize} は呼ばない。名前は、始めのコースとシーンの名前（入口からなら、外から来たまま）
   */
  private boolean isAuthorized(Actor actor) {
    return usecaseFactory.authorizer().canAuthorize(actor, course, sceneName)
        && scenario.authorize(actor, course, sceneName);
  }

  private static <S extends Scenes, D> Context<S, D> returned(Context<S, D> next, String where) {
    if (next == null) {
      throw new NullPointerException("振る舞いが、コンテキストを返さなかった: " + where);
    }
    return next;
  }

  /** シーンの場所の名前（{@code ドメイン.ユースケース.コース.シーン}）。誤りの文と、ログに使う */
  public String pathOf(Scenes scene) {
    return pathOf(domain(), name(), scene);
  }

  /** 入口の場所の名前（{@code ドメイン.ユースケース.endpoints.コース.シーン}）。コースとシーンの名前は、外から来たまま */
  public String entryPathOf(String course, String sceneName) {
    return entryPathOf(domain(), name(), course, sceneName);
  }

  /**
   * シーンの場所の名前（{@code ドメイン.ユースケース.コース.シーン}）。{@code Usecase} を持たない所（振る舞いの枠）から使う。
   *
   * @param domain ドメインの名前
   * @param usecase ユースケースの名前
   * @param scene シーン
   */
  public static String pathOf(String domain, String usecase, Scenes scene) {
    return domain
        + "."
        + usecase
        + "."
        + Scenes.courseOf(scene).name()
        + "."
        + Scenes.nameOf(scene);
  }

  /**
   * 入口の場所の名前（{@code ドメイン.ユースケース.endpoints.コース.シーン}）。{@code Usecase} を持たない所（振る舞いの枠）から使う。
   * コースとシーンの名前は、外から来たまま（確かめていない）。
   */
  public static String entryPathOf(String domain, String usecase, String course, String sceneName) {
    return domain + "." + usecase + ".endpoints." + course + "." + sceneName;
  }

  /** {@code ドメイン.ユースケース} */
  @Override
  public String toString() {
    return domain() + "." + name();
  }
}
