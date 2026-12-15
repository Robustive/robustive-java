package io.github.robustive;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 1 回の実行の結果（TypeScript の robustive-ts の {@code InteractResult}。{@code success} と {@code failure}）。sealed なので、
 * {@code switch} で、漏れなく扱える。
 *
 * <p>{@link #performed()} は、通ったコンテキストの並び。TypeScript の {@code performedScenario} と違い、入口から始めたときの、最初の
 * 「外から来た値のコンテキスト」は入らない（生の値は、シーンの型にできない）。入口から始めたかと、その名前は、{@link #start()} で分かる
 * （{@link Start.FromEntry}）。シーンから始めたときは、最初の要素が、そのシーン。
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public sealed interface Result<S extends Scene, D> {

  /** 実行の id（TypeScript の {@code id}。呼ぶ側が渡す） */
  String id();

  /** ユースケースの名前（TypeScript の {@code domain} と {@code usecase}） */
  Usecase usecase();

  /** 流したアクター（TypeScript の {@code actor}） */
  Actor actor();

  /** 始め方（入口からか、シーンからか） */
  Start<S> start();

  /** 通ったコンテキスト（変えられない並び） */
  List<Context<S, D>> performed();

  /** 始めた時刻（TypeScript の {@code startAt}） */
  Instant startedAt();

  /** かかった時間（TypeScript の {@code elapsedTimeMs}。単調な時計で測る） */
  Duration elapsed();

  /**
   * ゴールか、指示のあるコンテキストに着いた（TypeScript の {@code InteractResultType.success}）。
   *
   * @param performed 空でない。最後が、着いたコンテキスト
   */
  record Success<S extends Scene, D>(
      String id,
      Usecase usecase,
      Actor actor,
      Start<S> start,
      List<Context<S, D>> performed,
      Instant startedAt,
      Duration elapsed)
      implements Result<S, D> {

    public Success {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(usecase, "usecase");
      Objects.requireNonNull(actor, "actor");
      Objects.requireNonNull(start, "start");
      performed = List.copyOf(performed);
      if (performed.isEmpty() || !performed.getLast().isTerminal()) {
        throw new IllegalArgumentException("成功は、止まるコンテキストで終わる");
      }
      Objects.requireNonNull(startedAt, "startedAt");
      Objects.requireNonNull(elapsed, "elapsed");
    }

    /** 着いたコンテキスト（TypeScript の {@code lastSceneContext}） */
    public Context<S, D> last() {
      return performed.getLast();
    }
  }

  /**
   * 途中で止まった（TypeScript の {@code InteractResultType.failure}）。
   *
   * @param reason 失敗の種類
   */
  record Failure<S extends Scene, D>(
      String id,
      Usecase usecase,
      Actor actor,
      Start<S> start,
      List<Context<S, D>> performed,
      Instant startedAt,
      Duration elapsed,
      FailureReason reason)
      implements Result<S, D> {

    public Failure {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(usecase, "usecase");
      Objects.requireNonNull(actor, "actor");
      Objects.requireNonNull(start, "start");
      performed = List.copyOf(performed);
      Objects.requireNonNull(startedAt, "startedAt");
      Objects.requireNonNull(elapsed, "elapsed");
      Objects.requireNonNull(reason, "reason");
    }

    /**
     * 失敗する前に、最後に通ったコンテキスト（TypeScript の {@code failedSceneContext}）。入口で失敗したときと、権限で断ったときは、空。
     */
    public Optional<Context<S, D>> lastPerformed() {
      return performed.isEmpty() ? Optional.empty() : Optional.of(performed.getLast());
    }
  }
}
