package io.github.robustive;

import java.time.InstantSource;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 生成物の {@code R} の土台（Robustive-ts の {@code Robustive}）。ユースケースの登録と、流す設定（回数の上限、時計）を持つ。
 *
 * <p>生成物の {@code R} が、これを継ぎ、コンストラクタで、ユースケースごとに {@link #register} を呼び（{@link Scenario}
 * の作り方と、始めてよいかを確かめる {@link Authorizer} を渡す）、返った {@link UsecaseFactory} を、ドメインとユースケースとコースの型
 * （補完の効く {@code R.ドメイン.ユースケース.コース.シーン(値)}）に渡す。
 *
 * <pre>{@code
 * var R = new R();                         // 振る舞いは、あとで set で渡す
 * R.messaging.listConversations.basics.ユーザは会話の一覧を開く().set(delegate).interactedBy(actor);
 *
 * // 名前と生の値から（HTTP の層）。生成物の R が持つ、型の付いた usecaseFrom。振る舞いは、生成物の Delegates で渡す（指示の型が付いたまま）
 * Optional<Usecase<?, ResponseDirective>> usecase = R.usecaseFrom(domain, usecaseName, course, sceneName, raw,
 *     new R.Delegates(new R.Delegates.Messaging(() -> new ListConversationsBehavior(deps))));
 * if (usecase.isEmpty()) return notFound();
 * usecase.get().interactedBy(actor);
 * }</pre>
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts は、{@code Proxy}（実行時）で {@code R.ドメイン.ユースケース.コース.シーン}
 * を作る。Java には、同じ仕組みが無いので、生成物（型とメソッド）が持つ。登録するのは、{@code Scenario} のコンストラクタでなく、作り方
 * （{@link ScenarioFactory}）と、権限の表を引く関数（{@link Authorizer}。Robustive-ts は、表をライブラリが持つ）。振る舞いを呼ぶ回数に、上限を置く（回り続けないための止め）。名前（文字）からユースケースを引く口
 * （Robustive-ts の {@code Robustive#usecaseFrom}）と、委譲を作るもの（{@code usecaseFrom} の引数 {@code delegateProvider}）は、置いていない。名前から引くのは、
 * 生成物の {@code R} の {@code usecaseFrom(…, R.Delegates)} が受け持つ（ドメインとユースケースの名前で振り分け、{@link
 * UsecaseFactory#usecaseFrom} を呼び、型の付いたまま委譲を {@link Usecase#set} する）。Robustive-ts の {@code keys} と {@code
 * typeGuards} は、置いていない（名前は {@link #domains()} と {@link #usecasesOf}）。
 */
public abstract class Robustive {

  /** 振る舞いを呼ぶ回数の、既定の上限（入口を含む） */
  public static final int DEFAULT_STEP_LIMIT = 1_000;

  private final int stepLimit;
  private final InstantSource clock;
  private final Map<String, Map<String, UsecaseFactory<?, ?>>> usecaseFactories =
      new LinkedHashMap<>();

  /** 既定の上限（{@link #DEFAULT_STEP_LIMIT}）と、系の時計で作る */
  protected Robustive() {
    this(DEFAULT_STEP_LIMIT, InstantSource.system());
  }

  /**
   * @param stepLimit 振る舞いを呼ぶ回数の上限（1 回の実行で。入口を含む。1 以上）
   * @param clock 始めた時刻と終えた時刻（{@link InteractResult#startAt()}、{@link InteractResult#endAt()}）を読む時計。
   *     かかった時間は、単調な時計（{@link System#nanoTime()}）で測る
   */
  protected Robustive(int stepLimit, InstantSource clock) {
    if (stepLimit < 1) {
      throw new IllegalArgumentException("上限は、1 以上");
    }
    this.stepLimit = stepLimit;
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  /**
   * ユースケースを登録する。生成物（{@code R}）が、コンストラクタで呼ぶ（Robustive-ts で、{@code requirements} にユースケースを書く所に
   * 当たる）。
   *
   * <p>{@code authorizer} は、このユースケースを、どのアクターが、どのコースのどのシーンから始めてよいかを確かめる関数（生成物が、
   * 権限の表から作る）。流す頭で、委譲の {@link ScenarioDelegate#authorize} と AND を取る（{@link Usecase#interactedBy}）。だれでも
   * 通すときは、{@code (actor, course, sceneName) -> true} と書く。
   *
   * <p><b>Robustive-ts と変えている所</b>: Robustive-ts 1.5.0 は、権限の表（シナリオの {@code static authorizations}）と、アクターの
   * {@code kind} を、ライブラリが持ち、ライブラリが表を引く。Java は、生成物が、種別と表を持ち、表を引く関数（{@link Authorizer}）を、
   * ここに渡す。
   *
   * @param domain ドメインの名前（空にできない）
   * @param usecase ユースケースの名前（空にできない）
   * @param scenarioFactory {@link Scenario} の作り方（素の {@code Scenario} でよいときは {@code Scenario::new}）
   * @param authorizer 始めてよいかを確かめる関数（{@code null} にできない）
   * @throws NullPointerException 引数のどれかが {@code null}
   * @throws IllegalArgumentException ドメインか、ユースケースの名前が空
   * @throws IllegalStateException 同じドメインとユースケースを、2 回登録した
   */
  protected final <S extends Scenes, D> UsecaseFactory<S, D> register(
      String domain, String usecase, ScenarioFactory<S, D> scenarioFactory, Authorizer authorizer) {
    Objects.requireNonNull(domain, "domain");
    Objects.requireNonNull(usecase, "usecase");
    Objects.requireNonNull(scenarioFactory, "scenarioFactory");
    Objects.requireNonNull(authorizer, "authorizer");
    if (domain.isEmpty() || usecase.isEmpty()) {
      throw new IllegalArgumentException("ドメインと、ユースケースの名前は、空にできない");
    }
    UsecaseFactory<S, D> usecaseFactory =
        new UsecaseFactory<>(domain, usecase, scenarioFactory, authorizer, stepLimit, clock);
    synchronized (usecaseFactories) {
      Map<String, UsecaseFactory<?, ?>> usecases =
          usecaseFactories.computeIfAbsent(domain, key -> new LinkedHashMap<>());
      if (usecases.containsKey(usecase)) {
        throw new IllegalStateException("同じユースケースを、2 回登録した: " + domain + "." + usecase);
      }
      usecases.put(usecase, usecaseFactory);
    }
    return usecaseFactory;
  }

  /** 登録したドメインの名前（登録した順。変えられない写し） */
  public final Set<String> domains() {
    synchronized (usecaseFactories) {
      return Collections.unmodifiableSet(new LinkedHashSet<>(usecaseFactories.keySet()));
    }
  }

  /** ドメインに登録したユースケースの名前（登録した順。変えられない写し）。知らないドメインなら、空 */
  public final Set<String> usecasesOf(String domain) {
    synchronized (usecaseFactories) {
      Map<String, UsecaseFactory<?, ?>> usecases = usecaseFactories.get(domain);
      return usecases == null
          ? Set.of()
          : Collections.unmodifiableSet(new LinkedHashSet<>(usecases.keySet()));
    }
  }

  /**
   * 1 つのユースケースの {@link Usecase} を作るもの（{@link #register} が返す。{@link Scenario} を作る {@link ScenarioFactory}
   * と対になる）。Robustive-ts の {@code CourseSelector} に当たる（コースとシーンの名前で選ぶ所は、生成物が、型とメソッドで持つ）。
   *
   * @param <S> ユースケースのシーンの型
   * @param <D> 指示の型
   */
  public static final class UsecaseFactory<S extends Scenes, D> {

    private final String domain;
    private final String usecase;
    private final ScenarioFactory<S, D> scenarioFactory;
    private final Authorizer authorizer;
    private final int stepLimit;
    private final InstantSource clock;

    private UsecaseFactory(
        String domain,
        String usecase,
        ScenarioFactory<S, D> scenarioFactory,
        Authorizer authorizer,
        int stepLimit,
        InstantSource clock) {
      this.domain = domain;
      this.usecase = usecase;
      this.scenarioFactory = scenarioFactory;
      this.authorizer = authorizer;
      this.stepLimit = stepLimit;
      this.clock = clock;
    }

    /** ドメインの名前 */
    public String domain() {
      return domain;
    }

    /** ユースケースの名前 */
    public String usecase() {
      return usecase;
    }

    /**
     * シーンから始める {@link Usecase} を作る（Robustive-ts の {@code R.ドメイン.ユースケース.コース.シーン(値)}）。呼ぶたびに、新しい id
     * と、新しい {@link Scenario}。
     */
    public Usecase<S, D> startingWith(S scene) {
      return Usecase.startingWith(this, scene);
    }

    /**
     * コースとシーンの名前と生の値から、入口から始める {@link Usecase} を作る。呼ぶたびに、新しい id と、新しい {@link Scenario}。決まった id で
     * 流すときは、返った {@code Usecase} の {@link Usecase#withId}。
     *
     * <p>{@link #startingWith} との違い: シーン（record）からではなく、外から来た名前と生の値（{@link RawValues}）から始める。流したときの最初の
     * 1 歩で、委譲の {@link ScenarioDelegate#validateEntry} が呼ばれ、生の値を確かめて、始めのシーンを作る（{@link Usecase#startsFromEntry()} が
     * {@code true}）。
     *
     * <p>ユースケースが型で決まっている（{@link Robustive#register} の結果を持つ所で呼ぶ）ので、{@code Usecase<S, D>} が返り、型の付いた委譲を
     * {@link Usecase#set} できる（未検査のキャストが要らない）。ドメインとユースケースの名前で引かないので、空を返すことは無い。名前（文字）から
     * 引くのは、生成物の {@code R} の {@code usecaseFrom(…, R.Delegates)} で、中で、これを呼ぶ。
     *
     * <p>コースとシーンの名前は、ここでは確かめない。入口の無い名前は、流したときに、振る舞いの {@link ScenarioDelegate#validateEntry} が {@link
     * SceneNotFound} を投げ、{@link FailureReason.NoSuchScene} の失敗になる（{@link ScenarioDelegate#validateEntry} は、権限の確かめより先に
     * 呼ばれるので、権限の無いアクターでも、この失敗になる）。
     *
     * @param course 始めのコースの名前（外から来たまま。確かめない）
     * @param sceneName 入口のシーンの名前（外から来たまま。確かめない）
     * @param raw 本文の生の値
     * @throws NullPointerException {@code course}、{@code sceneName}、{@code raw} のどれかが {@code null}。登録した {@link
     *     ScenarioFactory} が {@code null} を返した
     */
    public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw) {
      return Usecase.fromEntry(this, course, sceneName, raw);
    }

    ScenarioFactory<S, D> scenarioFactory() {
      return scenarioFactory;
    }

    Authorizer authorizer() {
      return authorizer;
    }

    int stepLimit() {
      return stepLimit;
    }

    InstantSource clock() {
      return clock;
    }

    /** {@code ドメイン.ユースケース} */
    @Override
    public String toString() {
      return domain + "." + usecase;
    }
  }
}
