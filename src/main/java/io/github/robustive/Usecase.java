package io.github.robustive;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * 1 回分のユースケース（Robustive-ts の {@code Usecase}。実体は {@code UsecaseImple}）。生成物の、シーンと同じ名前の static なメソッド
 * （{@code R.ドメイン.ユースケース.コース.シーン(値)}）が返す。振る舞いを {@link #set} で渡し、{@link #interactedBy} で流す。
 *
 * <pre>{@code
 * var usecase = R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();
 * usecase.set(delegateMap.get(usecase)).interactedBy(actor);
 * }</pre>
 *
 * <p>作るのは、{@link UsecaseFactory#create}（シーンから）と、{@link UsecaseFactory#usecaseFrom}（コースとシーンの名前と生の値から。
 * 入口から）だけ。名前（文字）から引くのは {@link UsecaseFactoryMap#usecaseFrom}。作るたびに、新しい id（{@link UUID}）。決まった id で
 * 流すときは {@link #withId}。
 *
 * <p>今のコンテキスト（{@link #currentContext()}）を持つ。{@link #interactedBy} と {@link #progress} は、今のコンテキストから進め、進んだ
 * 先を、今のコンテキストにする（Robustive-ts と同じ）。1 つの {@code Usecase} を、2 つのスレッドから同時に進めない。
 *
 * <p>流れている間（{@link #interactedBy}、{@link #interactedByAsync} の仮想スレッドの中、{@link #progress}）は、振る舞いのどのメソッド
 * からも、{@link #currentId()} で、実行の id を読める。
 *
 * <p><b>Robustive-ts と変えている所</b>:
 *
 * <ul>
 *   <li>{@link #interactedBy} は、止めて待つ形（同期）。結果を、そのまま返す。呼び手を止めたくないときは、{@link #interactedByAsync}
 *       （仮想スレッド）。振る舞いを、非同期の型に染めないため。
 *   <li>権限が無く、行き先（{@link ScenarioDelegate#unauthorized}）も無いときは、投げずに、失敗の結果（{@link
 *       FailureReason.NotAuthorized}）を返し、{@link ScenarioDelegate#complete} を呼ぶ（Robustive-ts は {@code
 *       ActorNotAuthorizedToInteractIn} を投げ、{@code complete} を呼ばない）。失敗の扱いを 1 か所にし、断ったことを、ログに残すため。
 *       {@link #progress} は、Robustive-ts と同じく投げる（{@link ActorNotAuthorized}）。
 *   <li>権限の表とアクターの種別は、ライブラリが持たない。生成物が、表を引く関数（{@link Authorizer}）を {@link UsecaseFactory#of} に渡す。
 *   <li>入口から始められる（{@link UsecaseFactory#usecaseFrom}）。外から来た、型の付いていない値を、シーンの record に入れられないため。
 *       入口から始めたときは、入口（{@link ScenarioDelegate#validateEntry}）を、権限の確かめより先に呼ぶ。入口が失敗したら、権限を確かめずに、
 *       その失敗を返す。入口が終わりのシーン（値の理由のゴールか、指示つき）を返したら、権限を確かめずに、ふつうの成功で終える。
 *   <li>振る舞いを呼ぶ回数に、上限がある（{@link Robustive#stepLimit()}）。回り続けないための止め。
 *   <li>{@link #set} は、自分を返す（つなげて書くため）。
 *   <li>実行の id は、振る舞いの引数（Robustive-ts の {@code scenario.id}）でなく、{@link #currentId()} で読む。
 * </ul>
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public final class Usecase<S extends Scenes, D> {

  /** 流れている {@code Usecase}（{@link #currentId()} と、委譲の既定の入口が読む） */
  private static final ScopedValue<Usecase<?, ?>> RUNNING = ScopedValue.newInstance();

  private final UsecaseFactory<S, D> factory;
  private final String id;

  /** シーンから始めるときの、始めのシーン。入口から始めるときは {@code null} */
  private final S initialScene;

  private final String course;
  private final String sceneName;

  /** 入口から始めるときの、生の値。シーンから始めるときは {@code null} */
  private final RawValues raw;

  /** {@link #set} で渡した委譲。渡していなければ {@code null} */
  private ScenarioDelegate<S, D> delegate;

  /** 今のコンテキスト。入口から作り、まだ入口を呼んでいなければ {@code null} */
  private Context<S, D> current;

  /**
   * 始めのシーン（入口からなら、入口が返したシーン）から、もう進んだか（{@code next} か、{@code unauthorized} の行き先へ）。進めば、権限の表
   * （{@link Authorizer}）は、もう引かない（D-48）
   */
  private boolean progressed;

  /**
   * 流して（{@link #interactedBy} の成功か、{@link #progress}）、終わりのシーンに着いたか（D-47）。着いたら、もう流せない。作った
   * ばかりで、始めのシーンが終わりのシーンのとき（まだ流していない）は、{@code false}。指示つきのシーンから {@link #progress} で
   * 終わりでない所へ進んだら、{@code false} に戻る（D-49）
   */
  private boolean finished;

  private Usecase(
      UsecaseFactory<S, D> factory,
      String id,
      S initialScene,
      String course,
      String sceneName,
      RawValues raw) {
    this.factory = factory;
    this.id = Objects.requireNonNull(id, "id");
    this.initialScene = initialScene;
    this.course = course;
    this.sceneName = sceneName;
    this.raw = raw;
    this.current = initialScene == null ? null : Context.just(initialScene);
  }

  /** シーンから始める */
  static <S extends Scenes, D> Usecase<S, D> startingWith(UsecaseFactory<S, D> factory, S scene) {
    Objects.requireNonNull(scene, "scene");
    return new Usecase<>(
        factory, newId(), scene, Scenes.courseOf(scene).name(), Scenes.nameOf(scene), null);
  }

  /** 入口から始める */
  static <S extends Scenes, D> Usecase<S, D> fromEntry(
      UsecaseFactory<S, D> factory, String course, String sceneName, RawValues raw) {
    return new Usecase<>(
        factory,
        newId(),
        null,
        Objects.requireNonNull(course, "course"),
        Objects.requireNonNull(sceneName, "sceneName"),
        Objects.requireNonNull(raw, "raw"));
  }

  private static String newId() {
    return UUID.randomUUID().toString();
  }

  /**
   * 流れている実行の id（Robustive-ts の {@code scenario.id}）。振る舞いの中（{@link ScenarioDelegate#validateEntry}、{@link
   * ScenarioDelegate#authorize}、{@link ScenarioDelegate#unauthorized}、{@link ScenarioDelegate#next}、{@link
   * ScenarioDelegate#complete}）と、{@link #interactedBy} に渡した包む口の中で読める。{@link #interactedByAsync} では、仮想スレッドの中で
   * 読める。振る舞いが、自分で別のスレッドを起こすと、そこでは読めない。
   *
   * @throws IllegalStateException 流れの外で呼んだ
   */
  public static String currentId() {
    return running().id;
  }

  /** 流れている {@code Usecase}。流れの外なら {@link IllegalStateException} */
  static Usecase<?, ?> running() {
    if (!RUNNING.isBound()) {
      throw new IllegalStateException("流れの外では、読めない（Usecase.currentId() は、振る舞いの中で呼ぶ）");
    }
    return RUNNING.get();
  }

  /** 実行の id（Robustive-ts の {@code Usecase.id}） */
  public String id() {
    return id;
  }

  /** ドメインの名前（Robustive-ts の {@code Usecase.domain}） */
  public String domain() {
    return factory.domain();
  }

  /** ユースケースの名前（Robustive-ts の {@code Usecase.name}） */
  public String name() {
    return factory.usecase();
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

  UsecaseFactory<S, D> factory() {
    return factory;
  }

  /**
   * 今のコンテキスト（Robustive-ts の {@code Usecase.currentContext}）。作った直後は、始めのシーン。{@link #progress} や {@link
   * #interactedBy} で進むと、進んだ先。
   *
   * @throws IllegalStateException 入口から作り（{@link UsecaseFactory#usecaseFrom}）、まだ入口（{@link
   *     ScenarioDelegate#validateEntry}）を呼んでいない
   */
  public Context<S, D> currentContext() {
    if (current == null) {
      throw new IllegalStateException("入口から作った Usecase は、入口を呼ぶまで、コンテキストが無い: " + this);
    }
    return current;
  }

  /**
   * id を変えた写し。始めのシーン（か入口）から作り直す（もとが進んでいても、写しは進んでいない）。{@link #set} で渡した委譲は、写しにも渡す。
   * もとの {@code Usecase} は、変わらない。
   */
  public Usecase<S, D> withId(String id) {
    Usecase<S, D> copy = new Usecase<>(factory, id, initialScene, course, sceneName, raw);
    copy.delegate = delegate;
    return copy;
  }

  /** 振る舞いを渡す（Robustive-ts の {@code Usecase.set}）。前に渡したものは、置き換わる。つなげて書けるように、自分を返す。 */
  public Usecase<S, D> set(ScenarioDelegate<S, D> delegate) {
    this.delegate = Objects.requireNonNull(delegate, "delegate");
    return this;
  }

  /**
   * 今のコンテキストから、ゴールか、指示のあるコンテキストまで流す（Robustive-ts の {@code Usecase.interactedBy}）。{@code
   * interactedBy(actor, recursive -> recursive.get())} と同じ。
   *
   * @param actor 流すアクター
   * @return 結果。失敗も、投げずに返す
   */
  public InteractResult<S, D> interactedBy(Actor actor) {
    return interactedBy(actor, Supplier::get);
  }

  /**
   * 今のコンテキストから、ゴールか、指示のあるコンテキストまで流す（Robustive-ts の {@code Usecase.interactedBy(actor,
   * recursiveWrapper)}）。呼んだスレッドで、振る舞いを順に呼び、終わってから返る。
   *
   * <ol>
   *   <li>始めのシーン（X）を決める。入口から作り、まだ入口を呼んでいなければ、{@link ScenarioDelegate#validateEntry} を呼び、返ったもの
   *       （<b>権限の確かめより先</b>。だれに対しても呼ぶ）。入口が失敗したら（{@link SceneNotFound}、投げた、{@code null} を返した）、
   *       権限を確かめずに、その失敗で終える（通った並びは空）。入口が終わりのシーン（{@link Context#isTerminal()}: ゴールか、指示つき）を
   *       返したら、権限を確かめずに、ふつうの成功（{@link InteractResult.Success#unauthorized()} が {@code false}）で終える（通った並びは、
   *       そのシーンだけ）。ほかのときは、今のコンテキストが X。
   *   <li>権限を確かめる（呼ぶたびに。D-48）。まだ進んでいなければ（作ってから、{@code next} も {@code unauthorized} の行き先へも
   *       進んでいなければ）、{@link Authorizer#canAuthorize} と、{@link ScenarioDelegate#authorize} の AND（{@link Authorizer} が {@code
   *       false} なら、{@link ScenarioDelegate#authorize} は呼ばない）。進んだあと（{@link #progress} で進めた、前の流れが途中で失敗した）は、
   *       {@link ScenarioDelegate#authorize} だけ。渡すコースとシーンの名前は、まだ進んでいなければ {@link #course()} と {@link #scene()}
   *       （入口からなら、外から来たまま）、進んだあとは、今のコンテキストのもの。シーンから始めたときは、X が終わりのシーンでも確かめる。
   *   <li>通らなければ、{@link ScenarioDelegate#unauthorized} を、確かめたときと同じ名前で呼ぶ。goals のシーンのコンテキストが返れば、成功（{@link
   *       InteractResult.Success#unauthorized()} が {@code true}）で、通った並びは {@code [X, 返ったもの]}。{@code null} か、goals で
   *       ないシーンなら、{@link FailureReason.NotAuthorized} で、通った並びは {@code [X]}。
   *   <li>通れば、{@code recursiveWrapper} に、続き（{@code recursive}）を渡して呼ぶ。続きは、X から、コンテキストが止まるまで {@link
   *       ScenarioDelegate#next} を呼び、結果を作り、{@link ScenarioDelegate#complete} を呼んで、結果を返す。振る舞いを呼んだ回数（入口を
   *       含む。{@link ScenarioDelegate#unauthorized} は含まない）が、上限（流し始めるときに読んだ {@link Robustive#stepLimit()}）に
   *       着いても止まらなければ、{@link FailureReason.StepLimitExceeded}。
   * </ol>
   *
   * <p><b>包む範囲</b>: {@code recursiveWrapper} が包むのは、4 の続き（繰り返しと、結果を作って {@code complete} を呼ぶ所）だけ。1〜3（入口、
   * 権限、{@code unauthorized}）は、包みの外。1〜3 で終わるときは、{@code recursiveWrapper} を呼ばず、{@code complete} は、包みの外で
   * 呼ぶ。{@code recursiveWrapper} が返したものを、そのまま返す（{@code recursive} の結果と別のものを返すことは、止めない）。{@code
   * recursiveWrapper} が投げたら、そのまま出る。
   *
   * <p><b>{@code recursive} は、ちょうど 1 回呼ぶ</b>（D-46）。2 回め以降の呼び出しは、{@code recursive} の中で {@link
   * IllegalStateException} を投げる（包む口の中で出るので、包む側の後始末を通る。続きは流れず、{@code complete} は、もう呼ばない）。1 回も
   * 呼ばずに戻ったら、戻ったあとに {@link IllegalStateException} を投げる（{@code complete} は呼ばない）。どちらも、失敗の結果ではなく、例外
   * として出る。包む引数の無い形は、中で 1 回呼ぶので、当たらない。<b>Robustive-ts と変えている所</b>: Robustive-ts は確かめない
   * （呼ばなければ流れず、2 回呼べば {@code complete} が 2 回）。
   *
   * <p>振る舞い（入口、{@link ScenarioDelegate#unauthorized}、{@link Authorizer} を含む）が投げた {@link Exception} は、種類に分けて
   * {@link InteractResult.Failure} にする（{@link SceneNotFound}、{@link ShouldNotRunHere}、{@link NotImplementedYet} は、それぞれの
   * 種類。ほかは {@link FailureReason.BehaviorThrew}。もとの例外を持つ）。委譲を渡していないときの {@link ScenarioDelegate#next} と入口も、
   * {@link IllegalStateException} で {@link FailureReason.BehaviorThrew}。{@link InterruptedException} は、スレッドの割り込みの印を
   * 立て直してから、{@link FailureReason.BehaviorThrew} にする。{@link Error} は、捕まえない（そのまま出る。{@code complete} は呼ばない）。
   * {@code complete} が投げたときは、そのまま出る（結果は返らない）。
   *
   * @param actor 流すアクター
   * @param recursiveWrapper 続きを包む口（たとえば、トランザクションの文脈を用意して、{@code recursive.get()} を呼ぶ）
   * @return 結果（{@code recursiveWrapper} を呼んだときは、それが返したもの）。失敗も、投げずに返す
   * <p><b>終わった {@code Usecase} は、流せない</b>（D-47）。流して終わりのシーン（ゴールか、指示つき）に着いた {@code Usecase} なら、{@link
   * IllegalStateException} を投げる（{@code complete} も、{@code recursiveWrapper} も、呼ばない）。終わっていない所（{@link #progress}
   * で途中まで進めた、前の流れが途中で失敗した）からは、着いた所から続ける。作ったばかりで、始めのシーンが終わりのシーンのもの（まだ流して
   * いない）は、流せる（権限を確かめて、そのシーンで終える）。指示つきのシーンで止まったものは、{@link #progress} で 1 歩進め、進んだ先が
   * 終わりのシーンでなければ、また流せる（D-49）。始めから流し直すときは、{@link #withId} で写しを作る。
   * <b>Robustive-ts と変えている所</b>: Robustive-ts は、すぐ成功で返り、{@code complete} を、もう 1 回呼ぶ。
   *
   * @throws IllegalStateException 終わった {@code Usecase} を流した。{@code recursiveWrapper} が {@code recursive} を、呼ばなかった、2
   *     回以上呼んだ
   */
  public InteractResult<S, D> interactedBy(
      Actor actor,
      Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper) {
    Objects.requireNonNull(actor, "actor");
    Objects.requireNonNull(recursiveWrapper, "recursiveWrapper");
    if (finished) {
      // 終わった Usecase は、もう流せない。complete も包む口も呼ばない（D-47）
      throw new IllegalStateException(
          "終わった Usecase は、もう流せない（始めから流すときは、withId で写しを作る）: " + pathOf(current.scene()));
    }
    return ScopedValue.where(RUNNING, this)
        .call(() -> new Run(actor, Robustive.stepLimit()).interact(recursiveWrapper));
  }

  /**
   * {@link #interactedBy(Actor)} を、新しい仮想スレッド（{@link Thread#ofVirtual()}）の中で呼ぶ。{@code interactedByAsync(actor,
   * recursive -> recursive.get())} と同じ。
   *
   * @param actor 流すアクター
   * @return 結果で完了する {@link CompletableFuture}
   */
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(Actor actor) {
    return interactedByAsync(actor, Supplier::get);
  }

  /**
   * {@link #interactedBy(Actor, Function)} を、新しい仮想スレッド（{@link Thread#ofVirtual()}）の中で呼ぶ。すぐに戻る。結果で、返した
   * {@link CompletableFuture} を完了する。例外か {@link Error} が出たときは（終わった {@code Usecase} を流した、{@code recursive} を
   * 呼ばなかった、2 回以上呼んだときの {@link IllegalStateException} を含む）、その例外で完了する。{@code recursiveWrapper} も、仮想スレッドの
   * 中で走る（呼んだスレッドに結び付いたもの（{@link ScopedValue}、開いているトランザクション、ログの文脈）は、引き継がない。要るなら、{@code
   * recursiveWrapper} の中で用意する）。
   *
   * <p>Robustive-ts に当たる口は無い（Robustive-ts の {@code interactedBy} は、はじめから {@code Promise} を返す）。<b>Robustive-ts
   * と変えている所</b>: 振る舞いは、同期のまま書き、非同期にするのは、ここだけ（振る舞いの側に、非同期の型を入れない）。
   *
   * @param actor 流すアクター
   * @param recursiveWrapper 続きを包む口
   * @return 結果で完了する {@link CompletableFuture}
   */
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(
      Actor actor,
      Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper) {
    Objects.requireNonNull(actor, "actor");
    Objects.requireNonNull(recursiveWrapper, "recursiveWrapper");
    CompletableFuture<InteractResult<S, D>> future = new CompletableFuture<>();
    Thread.ofVirtual()
        .name("robustive-" + this + "-" + id)
        .start(() -> {
          try {
            future.complete(interactedBy(actor, recursiveWrapper));
          } catch (Throwable thrown) {
            future.completeExceptionally(thrown);
          }
        });
    return future;
  }

  /**
   * 今のコンテキストから、1 歩だけ進めて、進んだ先のコンテキストを返す（Robustive-ts の {@code Usecase.progress}）。{@link
   * ScenarioDelegate#complete} は呼ばない。結果（{@link InteractResult}）は作らない。上限に数えない。
   *
   * <ul>
   *   <li>入口から作り、まだ入口を呼んでいなければ、{@link ScenarioDelegate#validateEntry} を呼んで、始めのシーンを作るだけ（それを返す）。
   *       入口の 1 歩では、権限を確かめない。
   *   <li>今のコンテキストがゴールのシーン（コースが goals。指示の有る無しは問わない）なら、{@link IllegalStateException}。指示つきで、
   *       ゴールでないシーン（{@link #interactedBy} が止まった所）からは、ほかのシーンと同じに進む（D-49）。
   *   <li>呼ぶたびに、権限を確かめる（D-48。{@link #interactedBy} の 2 と同じ。表 {@link Authorizer} は、まだ進んでいないときだけ、委譲の
   *       {@link ScenarioDelegate#authorize} は毎回。名前は、まだ進んでいなければ始めの名前、進んだあとは今のコンテキストのもの）。断られたら、{@link ScenarioDelegate#unauthorized} のゴールに進む（それを返す）。ゴールが無ければ（{@code null} か、goals で
   *       ないシーン）、{@link ActorNotAuthorized} を投げる。
   *   <li>通れば、{@link ScenarioDelegate#next} を 1 回呼び、返ったものを返す。
   * </ul>
   *
   * <p><b>終わった印</b>（D-47、D-49）: 進んだ先が終わりのシーン（ゴールか、指示つき）なら、{@code Usecase} は終わった（そのあとの {@link
   * #interactedBy} は投げる）。指示つきのシーンで止まったものを、{@code progress} で終わりでない所へ進めたら、終わった印を外す（そのあとの
   * {@link #interactedBy} は、着いた所から続きを流す）。断られて {@code unauthorized} のゴールへ進んだら、終わったまま。
   *
   * <p>失敗は、例外で出る（振る舞いが投げたものを、そのまま。振る舞いが {@code null} を返したら {@link NullPointerException}）。
   *
   * @param actor 流すアクター
   * @return 進んだ先のコンテキスト（今のコンテキストにもなる）
   * @throws Exception 振る舞いが投げたもの。{@link ActorNotAuthorized}（今のコンテキストも、終わった印も、変わらない）。ゴールのシーンで
   *     呼んだときの {@link IllegalStateException}
   */
  public Context<S, D> progress(Actor actor) throws Exception {
    Objects.requireNonNull(actor, "actor");
    return ScopedValue.where(RUNNING, this).call(() -> step(actor));
  }

  private Context<S, D> step(Actor actor) throws Exception {
    if (current == null) {
      // 入口の 1 歩は、権限を確かめない（D-27、D-48）
      return reached(enter(actor));
    }
    if (isGoal(current)) {
      // ゴールからは進めない。指示つきで、ゴールでないシーンからは、ほかと同じに進む（D-49）
      throw new IllegalStateException("ゴールのシーンからは、進めない: " + pathOf(current.scene()));
    }
    if (!isAuthorized(actor)) {
      Context<S, D> goal = unauthorized(actor);
      if (!isGoal(goal)) {
        throw new ActorNotAuthorized(actor, domain(), name());
      }
      current = goal;
      progressed = true;
      return reached(goal);
    }
    Context<S, D> next = returned(requireDelegate().next(current, actor), pathOf(current.scene()));
    current = next;
    progressed = true;
    return reached(next);
  }

  /**
   * 着いた所で、終わった印を付け直す（D-47、D-49）。終わりのシーン（ゴールか、指示つき）なら付け、そうでなければ外す（指示つきのシーンから
   * {@link #progress} で、終わりでない所へ進んだら、また流せる）
   */
  private Context<S, D> reached(Context<S, D> context) {
    finished = context.isTerminal();
    return context;
  }

  /** 入口を呼び、返ったものを、今のコンテキストにする */
  private Context<S, D> enter(Actor actor) throws Exception {
    Context<S, D> entered =
        returned(
            requireDelegate().validateEntry(actor, course, sceneName, raw),
            entryPathOf(course, sceneName));
    current = entered;
    return entered;
  }

  /**
   * 権限の確かめ（D-48）。まだ進んでいなければ、{@link UsecaseFactory#of} に渡した {@link Authorizer} と、委譲の {@link
   * ScenarioDelegate#authorize} の AND（{@link Authorizer} が {@code false} なら、委譲は呼ばない）。進んだあとは、委譲の {@link
   * ScenarioDelegate#authorize} だけ。委譲が無ければ、委譲の分は {@code true}。名前は {@link #authorizingCourse()} と {@link
   * #authorizingSceneName()}
   */
  private boolean isAuthorized(Actor actor) {
    String atCourse = authorizingCourse();
    String atScene = authorizingSceneName();
    return (progressed || factory.authorizer().canAuthorize(actor, atCourse, atScene))
        && (delegate == null || delegate.authorize(actor, domain(), name(), atCourse, atScene));
  }

  /** 委譲の {@link ScenarioDelegate#unauthorized}（名前は、確かめたときと同じ）。委譲が無ければ {@code null}（行き先なし） */
  private Context<S, D> unauthorized(Actor actor) throws Exception {
    return delegate == null
        ? null
        : delegate.unauthorized(actor, authorizingCourse(), authorizingSceneName());
  }

  /** 権限を確かめるコースの名前。まだ進んでいなければ、始めの名前（入口からなら、外から来たまま）。進んだあとは、今のコンテキストのもの */
  private String authorizingCourse() {
    return progressed ? Scenes.courseOf(current.scene()).name() : course;
  }

  /** 権限を確かめるシーンの名前。まだ進んでいなければ、始めの名前（入口からなら、外から来たまま）。進んだあとは、今のコンテキストのもの */
  private String authorizingSceneName() {
    return progressed ? Scenes.nameOf(current.scene()) : sceneName;
  }

  /** goals のシーンのコンテキストか（指示が付いているだけでは、goal としない） */
  private static boolean isGoal(Context<?, ?> context) {
    return context != null && Scenes.courseOf(context.scene()) == Course.goals;
  }

  private ScenarioDelegate<S, D> requireDelegate() {
    ScenarioDelegate<S, D> given = delegate;
    if (given == null) {
      throw new IllegalStateException("振る舞い（ScenarioDelegate）が渡されていない: " + this);
    }
    return given;
  }

  private static <S extends Scenes, D> Context<S, D> returned(Context<S, D> next, String where) {
    if (next == null) {
      throw new NullPointerException("振る舞いが、コンテキストを返さなかった: " + where);
    }
    return next;
  }

  /** 失敗の種類。{@link InterruptedException} なら、割り込みの印を立て直す */
  private static FailureReason reasonOf(Exception error) {
    return switch (error) {
      case SceneNotFound notFound -> new FailureReason.NoSuchScene(notFound);
      case ShouldNotRunHere notHere -> new FailureReason.NotRunHere(notHere);
      case NotImplementedYet notYet -> new FailureReason.NotImplementedYet(notYet);
      case InterruptedException interrupted -> {
        Thread.currentThread().interrupt();
        yield new FailureReason.BehaviorThrew(interrupted);
      }
      default -> new FailureReason.BehaviorThrew(error);
    };
  }

  /** 1 回の {@link #interactedBy} の状態（通った並び、振る舞いを呼んだ回数、始めた時刻） */
  private final class Run {

    private final Actor actor;
    private final int stepLimit;
    private final Instant startAt = Instant.now();
    private final long began = System.nanoTime();
    private final List<Context<S, D>> performed = new ArrayList<>();
    private int steps;

    Run(Actor actor, int stepLimit) {
      this.actor = actor;
      this.stepLimit = stepLimit;
    }

    InteractResult<S, D> interact(
        Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper) {
      InteractResult<S, D> settled = settle();
      if (settled != null) {
        complete(settled);
        return settled;
      }
      // recursive は、ちょうど 1 回（D-46）。包む口が別のスレッドから呼んでも壊れないように、AtomicBoolean で印を付ける
      AtomicBoolean called = new AtomicBoolean();
      InteractResult<S, D> result =
          recursiveWrapper.apply(() -> {
            if (!called.compareAndSet(false, true)) {
              throw new IllegalStateException(
                  "包む口（recursiveWrapper）が、recursive を 2 回以上呼んだ: " + Usecase.this);
            }
            return proceed();
          });
      if (!called.get()) {
        throw new IllegalStateException(
            "包む口（recursiveWrapper）が、recursive を呼ばずに戻った: " + Usecase.this);
      }
      return result;
    }

    /** 包みの外: 入口と権限。ここで終わるなら、その結果。続けるなら {@code null} */
    private InteractResult<S, D> settle() {
      try {
        if (current == null) {
          steps++;
          Context<S, D> entered = enter(actor);
          performed.add(entered);
          // 入口が返した終わりのシーン（始めのシーンを作れなかった答え）は、権限を確かめずに、そのシーンで終える（D-26、D-27）
          if (entered.isTerminal()) {
            return success(false);
          }
        } else {
          performed.add(current);
        }
        // 権限は、interactedBy を呼ぶたびに確かめる（表は、まだ進んでいないときだけ。D-48）
        if (!isAuthorized(actor)) {
          Context<S, D> goal = unauthorized(actor);
          if (!isGoal(goal)) {
            return failure(new FailureReason.NotAuthorized());
          }
          performed.add(goal);
          current = goal;
          progressed = true;
          return success(true);
        }
        return null;
      } catch (Exception error) {
        return failure(reasonOf(error));
      }
    }

    /** 包みの中: 止まるまで進め、結果を作り、{@code complete} を呼ぶ */
    private InteractResult<S, D> proceed() {
      InteractResult<S, D> result = walk();
      complete(result);
      return result;
    }

    private InteractResult<S, D> walk() {
      try {
        Context<S, D> at = performed.getLast();
        while (!at.isTerminal()) {
          if (steps >= stepLimit) {
            return failure(new FailureReason.StepLimitExceeded(stepLimit));
          }
          steps++;
          at = returned(requireDelegate().next(at, actor), pathOf(at.scene()));
          performed.add(at);
          current = at;
          progressed = true;
        }
        return success(false);
      } catch (Exception error) {
        return failure(reasonOf(error));
      }
    }

    private void complete(InteractResult<S, D> result) {
      if (delegate != null) {
        delegate.complete(result);
      }
    }

    private InteractResult<S, D> success(boolean unauthorized) {
      // 成功は、いつも終わりのシーンで終わる（D-47）
      finished = true;
      Duration elapsed = Duration.ofNanos(System.nanoTime() - began);
      return new InteractResult.Success<>(
          id, domain(), name(), actor, performed, startAt, Instant.now(), elapsed, unauthorized);
    }

    private InteractResult<S, D> failure(FailureReason reason) {
      Duration elapsed = Duration.ofNanos(System.nanoTime() - began);
      return new InteractResult.Failure<>(
          id, domain(), name(), actor, performed, startAt, Instant.now(), elapsed, reason);
    }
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
   * シーンの場所の名前（{@code ドメイン.ユースケース.コース.シーン}）。{@code Usecase} を持たない所（道具が作る {@code <Usecase>Delegate}）から使う。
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
   * 入口の場所の名前（{@code ドメイン.ユースケース.endpoints.コース.シーン}）。{@code Usecase} を持たない所（道具が作る {@code <Usecase>Delegate}）から使う。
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
