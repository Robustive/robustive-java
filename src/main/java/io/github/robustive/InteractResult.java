package io.github.robustive;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 1 回の実行の結果（Robustive-ts の {@code InteractResult}。{@code success} と {@code failure}）。sealed なので、{@code switch}
 * で、漏れなく扱える。
 *
 * <p>{@link #performedScenario()} は、通ったコンテキストの並び。シーンから始めたときは、最初の要素が、そのシーン。入口から始めたときは、
 * 入口が返したコンテキストが最初（外から来た生の値は、シーンの型にできないので、入らない）。入口からか、その名前は、流した {@link Usecase}
 * （{@link Usecase#startsFromEntry()}、{@link Usecase#course()}、{@link Usecase#scene()}）で分かる。権限が無かったときは、
 * 始めのシーン（入口からなら、入口が返したもの）までが入る: 行き先（{@link ScenarioDelegate#unauthorized}）があれば {@code
 * [始めのシーン, 行き先]}（{@link Success#unauthorized()} が {@code true}）、無ければ {@code [始めのシーン]}（{@link
 * FailureReason.NotAuthorized}）。
 *
 * <p><b>Robustive-ts と変えている所</b>: 失敗の中身は、Robustive-ts の {@code error: Error} でなく、{@link FailureReason}（sealed）。
 * {@code switch} で、漏れなく扱えるように。かかった時間は、Robustive-ts の {@code elapsedTimeMs}（ミリ秒の数）でなく、単調な時計で測った
 * {@link Duration}。
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public sealed interface InteractResult<S extends Scenes, D> {

  /** 実行の id（Robustive-ts の {@code id}） */
  String id();

  /** ドメインの名前（Robustive-ts の {@code domain}） */
  String domain();

  /** ユースケースの名前（Robustive-ts の {@code usecase}） */
  String usecase();

  /** 流したアクター（Robustive-ts の {@code actor}） */
  Actor actor();

  /** 通ったコンテキスト（Robustive-ts の {@code performedScenario}。変えられない並び） */
  List<Context<S, D>> performedScenario();

  /** 始めた時刻（Robustive-ts の {@code startAt}。系の時計で、その場で読む） */
  Instant startAt();

  /** 終えた時刻（Robustive-ts の {@code endAt}。系の時計で、その場で読む） */
  Instant endAt();

  /** かかった時間（Robustive-ts の {@code elapsedTimeMs}。単調な時計（{@link System#nanoTime()}）で測る） */
  Duration elapsed();

  /**
   * ゴールか、指示のあるコンテキストに着いた（Robustive-ts の {@code InteractResultType.success}）。
   *
   * @param performedScenario 空でない。最後が、着いたコンテキスト
   * @param unauthorized 権限が無く、委譲の {@link ScenarioDelegate#unauthorized} が返した goal で終えたとき {@code true}
   *     （Robustive-ts 1.5.0 の {@code unauthorized}）。ふつうに流れて着いたときは {@code false}
   */
  record Success<S extends Scenes, D>(
      String id,
      String domain,
      String usecase,
      Actor actor,
      List<Context<S, D>> performedScenario,
      Instant startAt,
      Instant endAt,
      Duration elapsed,
      boolean unauthorized)
      implements InteractResult<S, D> {

    public Success {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(domain, "domain");
      Objects.requireNonNull(usecase, "usecase");
      Objects.requireNonNull(actor, "actor");
      performedScenario = List.copyOf(performedScenario);
      if (performedScenario.isEmpty() || !performedScenario.getLast().isTerminal()) {
        throw new IllegalArgumentException("成功は、止まるコンテキストで終わる");
      }
      Objects.requireNonNull(startAt, "startAt");
      Objects.requireNonNull(endAt, "endAt");
      Objects.requireNonNull(elapsed, "elapsed");
    }

    /** 着いたコンテキスト（Robustive-ts の {@code lastSceneContext}） */
    public Context<S, D> lastSceneContext() {
      return performedScenario.getLast();
    }
  }

  /**
   * 途中で止まった（Robustive-ts の {@code InteractResultType.failure}）。
   *
   * @param reason 失敗の種類（Robustive-ts の {@code error} に当たる）
   */
  record Failure<S extends Scenes, D>(
      String id,
      String domain,
      String usecase,
      Actor actor,
      List<Context<S, D>> performedScenario,
      Instant startAt,
      Instant endAt,
      Duration elapsed,
      FailureReason reason)
      implements InteractResult<S, D> {

    public Failure {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(domain, "domain");
      Objects.requireNonNull(usecase, "usecase");
      Objects.requireNonNull(actor, "actor");
      performedScenario = List.copyOf(performedScenario);
      Objects.requireNonNull(startAt, "startAt");
      Objects.requireNonNull(endAt, "endAt");
      Objects.requireNonNull(elapsed, "elapsed");
      Objects.requireNonNull(reason, "reason");
    }

    /**
     * 失敗する前に、最後に通ったコンテキスト（Robustive-ts の {@code failedSceneContext}）。入口で失敗したときは、空。権限で断ったときは、
     * 始めのシーン。
     */
    public Optional<Context<S, D>> failedSceneContext() {
      return performedScenario.isEmpty()
          ? Optional.empty()
          : Optional.of(performedScenario.getLast());
    }
  }
}
