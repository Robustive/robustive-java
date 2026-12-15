package io.github.robustive;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * シナリオを、ゴールか、指示のあるコンテキストまで、順に流す（TypeScript の robustive-ts の {@code UsecaseImple.interactedBy}）。
 *
 * <p>ふつうは、{@link Choreography#interactedBy} から呼ぶ（回数の上限と時計を変えたいときに、これを直に使う）。
 *
 * <p>止めて待つ形（同期）。呼んだスレッドで、振る舞いを順に呼び、終わってから返る。スレッドを作らない。状態を持たないので、1 つを、
 * どのスレッドから、同時に使ってもよい（仮想スレッドの前提は、置かない）。
 *
 * <p>流れ:
 *
 * <ol>
 *   <li>{@link Actor#isAuthorizedTo} が {@code false} なら、振る舞いを 1 つも呼ばずに {@link FailureReason.NotAuthorized}。
 *   <li>入口から始めるときは、最初の 1 歩で {@link Choreography#entry} を呼ぶ。シーンから始めるときは、そのシーンが最初のコンテキスト。
 *   <li>コンテキストが止まる（{@link Context#isTerminal()}: goals か、指示がある）まで、{@link Choreography#next} を呼ぶ。
 *   <li>振る舞いを呼んだ回数（入口を含む）が上限に着いても止まらなければ、{@link FailureReason.StepLimitExceeded}。
 *   <li>結果を、{@link Completion} に 1 回だけ渡してから、返す。
 * </ol>
 *
 * <p>振る舞いが投げた {@link Exception} は、種類に分けて {@link Result.Failure} にする（{@link SceneNotFound}、{@link
 * ShouldNotRunHere}、{@link NotImplementedYet} は、それぞれの種類。ほかは {@link FailureReason.BehaviorThrew}。もとの例外を持つ）。{@link
 * InterruptedException} は、スレッドの割り込みの印を立て直してから、{@link FailureReason.BehaviorThrew} にする。{@link Error}
 * （メモリが尽きた、など）は、捕まえない（そのまま出る。完了の受け口は、呼ばない）。
 */
public final class Scenario {

  /** 振る舞いを呼ぶ回数の、既定の上限（入口を含む） */
  public static final int DEFAULT_STEP_LIMIT = 1_000;

  private final int stepLimit;
  private final InstantSource clock;

  /** 既定の上限と、系の時計で作る */
  public Scenario() {
    this(DEFAULT_STEP_LIMIT, InstantSource.system());
  }

  /**
   * @param stepLimit 振る舞いを呼ぶ回数の上限（入口を含む。1 以上）
   * @param clock 始めた時刻（{@link Result#startedAt()}）を読む時計。かかった時間は、単調な時計（{@link System#nanoTime()}）で測る
   */
  public Scenario(int stepLimit, InstantSource clock) {
    if (stepLimit < 1) {
      throw new IllegalArgumentException("上限は、1 以上");
    }
    this.stepLimit = stepLimit;
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  /** 振る舞いを呼ぶ回数の上限 */
  public int stepLimit() {
    return stepLimit;
  }

  /**
   * 1 回、流す。
   *
   * @param id 実行の id（ログで、要求と結び付ける。Usecase API では、本文の {@code meta.id} か、新しく作ったもの）
   * @param actor 流すアクター（振る舞いが持つアクターと、同じものを渡す）
   * @param choreography この実行のための振る舞い（1 回ごとに作る）
   * @param start 始め方
   * @param completion 完了の受け口（ちょうど 1 回、呼ぶ）
   * @return 結果。失敗も、投げずに返す
   */
  public <S extends Scene, D> Result<S, D> run(
      String id,
      Actor actor,
      Choreography<S, D> choreography,
      Start<S> start,
      Completion completion) {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(actor, "actor");
    Objects.requireNonNull(choreography, "choreography");
    Objects.requireNonNull(start, "start");
    Objects.requireNonNull(completion, "completion");
    Usecase usecase = Objects.requireNonNull(choreography.usecase(), "usecase");

    Instant startedAt = clock.instant();
    long began = System.nanoTime();
    List<Context<S, D>> performed = new ArrayList<>();
    FailureReason failure = walk(actor, choreography, usecase, start, performed);
    Duration elapsed = Duration.ofNanos(System.nanoTime() - began);

    Result<S, D> result =
        failure == null
            ? new Result.Success<>(id, usecase, actor, start, performed, startedAt, elapsed)
            : new Result.Failure<>(
                id, usecase, actor, start, performed, startedAt, elapsed, failure);
    completion.complete(result);
    return result;
  }

  /** 流して、通ったコンテキストを {@code performed} に足す。成功なら {@code null}、失敗なら、その種類 */
  private <S extends Scene, D> FailureReason walk(
      Actor actor,
      Choreography<S, D> choreography,
      Usecase usecase,
      Start<S> start,
      List<Context<S, D>> performed) {
    try {
      if (!actor.isAuthorizedTo(usecase)) {
        return new FailureReason.NotAuthorized();
      }
      int steps = 0;
      Context<S, D> current;
      switch (start) {
        case Start.FromScene<S>(S scene) -> current = Context.just(scene);
        case Start.FromEntry<S>(String course, String sceneName, RawValues raw) -> {
          steps++;
          current = returned(choreography.entry(course, sceneName, raw), "入口");
        }
      }
      performed.add(current);
      while (!current.isTerminal()) {
        if (steps >= stepLimit) {
          return new FailureReason.StepLimitExceeded(stepLimit);
        }
        steps++;
        current = returned(choreography.next(current.scene()), usecase.pathOf(current.scene()));
        performed.add(current);
      }
      return null;
    } catch (SceneNotFound error) {
      return new FailureReason.NoSuchScene(error);
    } catch (ShouldNotRunHere error) {
      return new FailureReason.NotRunHere(error);
    } catch (NotImplementedYet error) {
      return new FailureReason.NotImplementedYet(error);
    } catch (InterruptedException error) {
      Thread.currentThread().interrupt();
      return new FailureReason.BehaviorThrew(error);
    } catch (Exception error) {
      return new FailureReason.BehaviorThrew(error);
    }
  }

  private static <S extends Scene, D> Context<S, D> returned(Context<S, D> next, String where) {
    if (next == null) {
      throw new NullPointerException("振る舞いが、コンテキストを返さなかった: " + where);
    }
    return next;
  }
}
