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
 * }</pre>
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts は、{@code Proxy}（実行時）で {@code R.ドメイン.ユースケース.コース.シーン}
 * を作る。Java には、同じ仕組みが無いので、生成物（型とメソッド）が持つ。登録するのは、{@code Scenario} のコンストラクタでなく、作り方
 * （{@link ScenarioFactory}）。振る舞いを呼ぶ回数に、上限を置く（回り続けないための止め）。名前と生の値からの口（{@link #usecaseFrom}）は、
 * 入口から始める（{@link #usecaseFrom} の説明）。Robustive-ts の {@code keys} と {@code typeGuards} は、置いていない（名前は {@link
 * #domains()} と {@link #usecasesOf}）。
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
   * ScenarioFactory} が作る {@link Scenario} に持たせる。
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
    UsecaseFactory<?, ?> usecaseFactory;
    synchronized (usecaseFactories) {
      Map<String, UsecaseFactory<?, ?>> usecases = usecaseFactories.get(domain);
      usecaseFactory = usecases == null ? null : usecases.get(usecase);
    }
    if (usecaseFactory == null) {
      return Optional.empty();
    }
    return Optional.of(usecaseFactory.fromEntry(course, sceneName, raw));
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

    /** 入口から始める {@link Usecase} を作る（{@link Robustive#usecaseFrom} が使う）。名前は、ここでは確かめない */
    Usecase<S, D> fromEntry(String course, String sceneName, RawValues raw) {
      return Usecase.fromEntry(this, course, sceneName, raw);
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
