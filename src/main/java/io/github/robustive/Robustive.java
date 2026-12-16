package io.github.robustive;

import java.time.InstantSource;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 生成物の {@code R} の土台（Robustive-ts の {@code Robustive}）。ユースケースの登録と、名前からの引きと、流す設定（回数の上限、時計）を持つ。
 *
 * <p>生成物の {@code R} が、これを継ぎ、コンストラクタで、ユースケースごとに {@link #register} を呼び、返った {@link UsecaseFactory}
 * を、ドメインとユースケースとコースの型（補完の効く {@code R.ドメイン.ユースケース.コース.シーン(値)}）に渡す。
 *
 * <pre>{@code
 * var R = new R();                         // 振る舞いは、あとで set で渡す
 * R.messaging.listConversations.basics.ユーザは会話の一覧を開く().set(delegate).interactedBy(actor);
 *
 * // 名前と生の値から（HTTP の層）
 * Optional<Usecase<?, ?>> usecase = R.usecaseFrom(domain, usecaseName, course, sceneName, raw);
 * if (usecase.isEmpty()) return notFound();
 * usecase.get().interactedBy(actor);
 *
 * // 名前と生の値から。振る舞いは、その場で、生成物の Delegates で渡す（生成物の R が持つ、型の付いた usecaseFrom。指示の型が付いたまま）
 * Optional<Usecase<?, ResponseDirective>> typed = R.usecaseFrom(domain, usecaseName, course, sceneName, raw,
 *     new R.Delegates(new R.Delegates.Messaging(() -> new ListConversationsBehavior(deps))));
 *
 * // 名前と生の値から。生成物を通さずに、名前だけで流す（この型の口。委譲の型を確かめない）
 * R.usecaseFrom(domain, usecaseName, course, sceneName, raw,
 *     (d, u) -> new ListConversationsBehavior(deps));
 * }</pre>
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts は、{@code Proxy}（実行時）で {@code R.ドメイン.ユースケース.コース.シーン}
 * を作る。Java には、同じ仕組みが無いので、生成物（型とメソッド）が持つ。登録するのは、{@code Scenario} のコンストラクタでなく、作り方
 * （{@link ScenarioFactory}）。振る舞いを呼ぶ回数に、上限を置く（回り続けないための止め）。名前と生の値からの口（{@link #usecaseFrom}）は、
 * 入口から始める（{@link #usecaseFrom} の説明）。{@code delegateProvider}（{@link DelegateProvider}）が返す委譲の型は、名前が
 * {@code String} なので、コンパイラが確かめない（型を守るのは、生成物の {@code R} が持つ、型の付いた {@code usecaseFrom(…,
 * R.Delegates)}）。Robustive-ts の {@code keys} と {@code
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
   * @param domain ドメインの名前（空にできない）
   * @param usecase ユースケースの名前（空にできない）
   * @param scenarioFactory {@link Scenario} の作り方（素の {@code Scenario} でよいときは {@code Scenario::new}）
   * @throws IllegalStateException 同じドメインとユースケースを、2 回登録した
   */
  protected final <S extends Scene, D> UsecaseFactory<S, D> register(
      String domain, String usecase, ScenarioFactory<S, D> scenarioFactory) {
    Objects.requireNonNull(domain, "domain");
    Objects.requireNonNull(usecase, "usecase");
    Objects.requireNonNull(scenarioFactory, "scenarioFactory");
    if (domain.isEmpty() || usecase.isEmpty()) {
      throw new IllegalArgumentException("ドメインと、ユースケースの名前は、空にできない");
    }
    UsecaseFactory<S, D> usecaseFactory =
        new UsecaseFactory<>(domain, usecase, scenarioFactory, stepLimit, clock);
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

  /**
   * 名前と生の値から、入口から始める {@link Usecase} を作る（Robustive-ts の {@code Robustive#usecaseFrom}。HTTP の層が、外から来た名前で
   * 使う）。知らないドメインか、ユースケースなら、空（投げない）。呼ぶたびに、新しい id と、新しい {@link Scenario}。決まった id で流すときは、
   * 返った {@code Usecase} の {@link Usecase#withId}。
   *
   * <p>返るのは、型の付いていない {@code Usecase<?, ?>}。型の付いた委譲は {@link Usecase#set} できないので、振る舞いは、登録した {@link
   * ScenarioFactory} が作る {@link Scenario} に持たせるか、{@link DelegateProvider} を受ける口（{@link #usecaseFrom(String,
   * String, String, String, RawValues, DelegateProvider)}）で渡す。
   *
   * <p><b>Robustive-ts と変えている所</b>: Robustive-ts 2.0.0 の {@code usecaseFrom(domain, usecase, course, scene,
   * associatedValues?, id?)} は、コースとシーンも作る時点で照合し、見つからなければ {@code undefined} を返す。こちらは、コースとシーンの名前を
   * ここでは確かめない（入口の無い名前は、流したときに、振る舞いの {@link ScenarioDelegate#entry} が {@link SceneNotFound} を投げ、{@link
   * FailureReason.NoSuchScene} の失敗になる）。外から来た値は、型の付いていない生の値（{@link RawValues}）で受け、入口で確かめる。id は、引数で
   * 受けず、{@link Usecase#withId} で変える。
   *
   * @param domain ドメインの名前（外から来たまま）
   * @param usecase ユースケースの名前（外から来たまま）
   * @param course 始めのコースの名前（外から来たまま。確かめない）
   * @param sceneName 入口のシーンの名前（外から来たまま。確かめない）
   * @param raw 本文の生の値
   * @throws NullPointerException ドメインとユースケースが登録にあり、{@code course}、{@code sceneName}、{@code raw} のどれかが {@code
   *     null}
   */
  public final Optional<Usecase<?, ?>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw) {
    return usecaseFactoryOf(domain, usecase)
        .map(usecaseFactory -> usecaseFactory.usecaseFrom(course, sceneName, raw));
  }

  /**
   * 名前と生の値から、入口から始める {@link Usecase} を作り、{@code delegateProvider} が作った委譲を渡す（Robustive-ts 1.3.0 の
   * {@code usecaseFrom} の 7 つめの引数 {@code delegateProvider} に当たる）。ほかは、{@link #usecaseFrom(String, String,
   * String, String, RawValues)} と同じ。
   *
   * <p>ドメインとユースケースの名前が登録にあるときだけ、{@link DelegateProvider#delegateFor} を、その名前で、ちょうど 1 回呼び、返った委譲を、
   * 作った {@code Usecase} に渡す（{@link Usecase#set} と同じ。登録した {@link ScenarioFactory} が作った {@link Scenario}
   * がもとから持っていた委譲は、入れ替わる。{@link Usecase#withId} の写しにも引き継ぐ）。名前が登録に無ければ、{@code delegateFor}
   * を呼ばずに、空。{@code delegateFor} が投げた例外は、そのまま出る。
   *
   * <p><b>Robustive-ts と変えている所</b>: Robustive-ts は、ドメインとユースケースの名前が型なので、委譲の型（シーンと指示の型）を、
   * コンパイラが確かめる。こちらは、名前が {@code String} なので、確かめられない（作るときも、確かめない）。型の合わない委譲を渡すと、流したときに、
   * その委譲の振る舞いが、そのまま呼ばれる。委譲の入口が、その入口の名前を知らなければ、振る舞いの {@link ScenarioDelegate#entry} が {@link
   * SceneNotFound} を投げ、{@link FailureReason.NoSuchScene} の失敗になる（通ったコンテキストは無い）。知っていれば、その委譲のシーンで
   * 最後まで流れ、結果に、そのユースケースの型でないシーンが入る（投げない。結果のシーンを、そのユースケースの型として読んだ所で、{@link
   * ClassCastException}）。この口は、生成物を通さずに、名前だけで流すときに使う（ラムダか、手で書いた {@link DelegateProvider} を渡す）。
   * 型を守りたいときは、生成物の {@code R} が持つ、型の付いた {@code usecaseFrom(…, R.Delegates)} を使う（{@code R.Delegates} は、
   * ユースケースごとに、型の決まったフィールドを持ち、{@link DelegateProvider} を実装しない）。
   *
   * @param domain ドメインの名前（外から来たまま）
   * @param usecase ユースケースの名前（外から来たまま）
   * @param course 始めのコースの名前（外から来たまま。確かめない）
   * @param sceneName 入口のシーンの名前（外から来たまま。確かめない）
   * @param raw 本文の生の値
   * @param delegateProvider 委譲を作るもの
   * @throws NullPointerException {@code delegateProvider} が {@code null}（名前に関わらず）。ドメインとユースケースが登録にあり、{@code
   *     course}、{@code sceneName}、{@code raw} のどれかが {@code null}。{@link DelegateProvider#delegateFor} が {@code
   *     null} を返した
   */
  public final Optional<Usecase<?, ?>> usecaseFrom(
      String domain,
      String usecase,
      String course,
      String sceneName,
      RawValues raw,
      DelegateProvider delegateProvider) {
    Objects.requireNonNull(delegateProvider, "delegateProvider");
    return usecaseFactoryOf(domain, usecase)
        .map(usecaseFactory -> usecaseFactory.fromEntry(course, sceneName, raw, delegateProvider));
  }

  /** 登録から引く。無ければ空 */
  private Optional<UsecaseFactory<?, ?>> usecaseFactoryOf(String domain, String usecase) {
    synchronized (usecaseFactories) {
      Map<String, UsecaseFactory<?, ?>> usecases = usecaseFactories.get(domain);
      return Optional.ofNullable(usecases == null ? null : usecases.get(usecase));
    }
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
  public static final class UsecaseFactory<S extends Scene, D> {

    private final String domain;
    private final String usecase;
    private final ScenarioFactory<S, D> scenarioFactory;
    private final int stepLimit;
    private final InstantSource clock;

    private UsecaseFactory(
        String domain,
        String usecase,
        ScenarioFactory<S, D> scenarioFactory,
        int stepLimit,
        InstantSource clock) {
      this.domain = domain;
      this.usecase = usecase;
      this.scenarioFactory = scenarioFactory;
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
     * 1 歩で、委譲の {@link ScenarioDelegate#entry} が呼ばれ、生の値を確かめて、始めのシーンを作る（{@link Usecase#startsFromEntry()} が
     * {@code true}）。
     *
     * <p>{@link Robustive#usecaseFrom(String, String, String, String, RawValues)} との違い: ユースケースが型で決まっている（{@link
     * Robustive#register} の結果を持つ所で呼ぶ）ので、{@code Usecase<?, ?>} でなく {@code Usecase<S, D>} が返り、型の付いた委譲を
     * {@link Usecase#set} できる（未検査のキャストが要らない）。ドメインとユースケースの名前で引かないので、空を返すことは無い。流したときの動きは、
     * 同じ名前と生の値で {@link Robustive#usecaseFrom(String, String, String, String, RawValues)} が作ったものと同じ。
     *
     * <p>コースとシーンの名前は、ここでは確かめない。入口の無い名前は、流したときに、振る舞いの {@link ScenarioDelegate#entry} が {@link
     * SceneNotFound} を投げ、{@link FailureReason.NoSuchScene} の失敗になる。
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

    /**
     * 入口から始める {@link Usecase} を作り、{@code delegateProvider} が作った委譲を渡す（{@link Robustive#usecaseFrom(String,
     * String, String, String, RawValues, DelegateProvider)} が使う）。{@code delegateFor} は、ちょうど 1 回呼ぶ
     */
    Usecase<S, D> fromEntry(
        String course, String sceneName, RawValues raw, DelegateProvider delegateProvider) {
      Usecase<S, D> created = usecaseFrom(course, sceneName, raw);
      ScenarioDelegate<?, ?> provided =
          Objects.requireNonNull(
              delegateProvider.delegateFor(domain, usecase),
              () -> "DelegateProvider が null を返した: " + this);
      // 名前から引いたので、委譲の型は確かめられない（Robustive#usecaseFrom の説明）。未検査のキャストは、ここだけ
      @SuppressWarnings("unchecked")
      ScenarioDelegate<S, D> delegate = (ScenarioDelegate<S, D>) provided;
      return created.set(delegate);
    }

    ScenarioFactory<S, D> scenarioFactory() {
      return scenarioFactory;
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
