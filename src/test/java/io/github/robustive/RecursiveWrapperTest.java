package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/**
 * {@link Usecase#interactedBy(Actor, Function)}: 包む口は、繰り返しと complete だけを包む。入口、権限、unauthorized は、包みの外。
 * 包みの外で終わるときは、包む口を呼ばない
 */
class RecursiveWrapperTest {

  private static final String COUNT = "システムは数を減らす";
  private static final SampleActor.SignedIn ME = new SampleActor.SignedIn(new AccountId("a-1"));

  /** 包む口が用意する文脈（inspector の、トランザクションの文脈に当たる） */
  private static final ScopedValue<String> TX = ScopedValue.newInstance();

  /** 呼ばれた順 */
  private final List<String> calls = new CopyOnWriteArrayList<>();

  /** 書き留める委譲。complete では、文脈が見えるかも書く */
  private final class Probe extends ScenarioDelegateWrapper<Countdown, ResponseDirective> {
    boolean authorizeReturns = true;
    Context<Countdown, ResponseDirective> unauthorizedReturns;
    Context<Countdown, ResponseDirective> entryReturns;
    Exception throwsFromEntry;

    Probe() {
      super(new CountdownBehavior());
    }

    @Override
    public Context<Countdown, ResponseDirective> next(
        Context<Countdown, ResponseDirective> to, Actor actor) throws Exception {
      calls.add("next " + (TX.isBound() ? TX.get() : "文脈なし"));
      return super.next(to, actor);
    }

    @Override
    public Context<Countdown, ResponseDirective> validateEntry(
        Actor actor, String course, String sceneName, RawValues raw) throws Exception {
      calls.add("entry " + (TX.isBound() ? TX.get() : "文脈なし"));
      if (throwsFromEntry != null) {
        throw throwsFromEntry;
      }
      return entryReturns != null
          ? entryReturns
          : super.validateEntry(actor, course, sceneName, raw);
    }

    @Override
    public boolean authorize(
        Actor actor, String domain, String usecase, String course, String sceneName) {
      calls.add("authorize");
      return authorizeReturns;
    }

    @Override
    public Context<Countdown, ResponseDirective> unauthorized(
        Actor actor, String course, String sceneName) {
      calls.add("unauthorized");
      return unauthorizedReturns;
    }

    @Override
    public void complete(InteractResult<Countdown, ResponseDirective> result) {
      calls.add("complete " + (TX.isBound() ? TX.get() : "文脈なし"));
    }
  }

  private Usecase<Countdown, ResponseDirective> entry(long count, boolean table) {
    return UsecaseFactory.<Countdown, ResponseDirective>of(
            "sample",
            "countdown",
            (actor, course, sceneName) -> {
              calls.add("canAuthorize");
              return table;
            })
        .usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", count)));
  }

  /** 文脈を用意して、続きを呼ぶ包む口 */
  private Function<
          Supplier<InteractResult<Countdown, ResponseDirective>>,
          InteractResult<Countdown, ResponseDirective>>
      transaction(String name) {
    return recursive -> {
      calls.add("包む口の頭");
      var result = ScopedValue.where(TX, name).call(recursive::get);
      calls.add("包む口の終わり");
      return result;
    };
  }

  @Test
  void 包む口は_入口と権限のあとに呼ばれ_繰り返しとcompleteを包み_続きの結果をそのまま返す() {
    var returned = new CopyOnWriteArrayList<InteractResult<?, ?>>();
    var result =
        entry(1, true)
            .set(new Probe())
            .interactedBy(
                ME,
                recursive -> {
                  calls.add("包む口の頭");
                  var inner = ScopedValue.where(TX, "tx-1").call(recursive::get);
                  returned.add(inner);
                  calls.add("包む口の終わり");
                  return inner;
                });

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(returned).containsExactly(result);
    assertThat(calls)
        .containsExactly(
            "entry 文脈なし",
            "canAuthorize",
            "authorize",
            "包む口の頭",
            "next tx-1",
            "next tx-1",
            "complete tx-1",
            "包む口の終わり");
  }

  @Test
  void 包まない形は_続きをそのまま呼ぶのと同じ() {
    var result = entry(1, true).set(new Probe()).interactedBy(ME);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(calls)
        .containsExactly(
            "entry 文脈なし", "canAuthorize", "authorize", "next 文脈なし", "next 文脈なし", "complete 文脈なし");
  }

  @Test
  void シーンから始め_始めのシーンが終わりのシーンでも_通れば包む口を呼ぶ() {
    // 雛形の表は、goals から始めることを許せないので、だれでも通す表で作る（表は、書き留めない）
    var result =
        UsecaseFactory.<Countdown, ResponseDirective>of(
                "sample", "countdown", (actor, course, sceneName) -> true)
            .create(new Countdown.Goals.システムは数え終わったことを伝える())
            .set(new Probe())
            .interactedBy(ME, transaction("tx"));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(calls).containsExactly("authorize", "包む口の頭", "complete tx", "包む口の終わり");
  }

  @Test
  void 入口が失敗したとき_包む口は呼ばれず_completeは包みの外で呼ばれる() {
    var probe = new Probe();
    probe.throwsFromEntry = new IllegalArgumentException("壊れた値");

    var result = entry(1, true).set(probe).interactedBy(ME, transaction("tx"));

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.BehaviorThrew.class);
    assertThat(calls).containsExactly("entry 文脈なし", "complete 文脈なし");
  }

  @Test
  void 入口が終わりのシーンを返したとき_包む口は呼ばれず_completeは包みの外で呼ばれる() {
    var probe = new Probe();
    probe.entryReturns = Context.just(new Countdown.Goals.システムは数え終わったことを伝える());

    var result = entry(1, true).set(probe).interactedBy(ME, transaction("tx"));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(calls).containsExactly("entry 文脈なし", "complete 文脈なし");
  }

  @Test
  void 権限で断られ_行き先のgoalで終えるとき_包む口は呼ばれない() {
    var probe = new Probe();
    probe.unauthorizedReturns = Context.just(new Countdown.Goals.システムは数え終わったことを伝える());

    var result = entry(1, false).set(probe).interactedBy(ME, transaction("tx"));

    assertThat(((InteractResult.Success<?, ?>) result).unauthorized()).isTrue();
    assertThat(calls)
        .containsExactly("entry 文脈なし", "canAuthorize", "unauthorized", "complete 文脈なし");
  }

  @Test
  void 権限で断られ_NotAuthorizedのとき_包む口は呼ばれない() {
    var probe = new Probe();
    probe.authorizeReturns = false;

    var result = entry(1, true).set(probe).interactedBy(ME, transaction("tx"));

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isEqualTo(new FailureReason.NotAuthorized());
    assertThat(calls)
        .containsExactly(
            "entry 文脈なし", "canAuthorize", "authorize", "unauthorized", "complete 文脈なし");
  }

  @Test
  void 非同期では_包む口も_仮想スレッドの中で走り_文脈が振る舞いに届く() throws Exception {
    var threads = new CopyOnWriteArrayList<Boolean>();

    var result =
        entry(1, true)
            .set(new Probe())
            .interactedByAsync(
                ME,
                recursive -> {
                  threads.add(Thread.currentThread().isVirtual());
                  return ScopedValue.where(TX, "tx-async").call(recursive::get);
                })
            .get(10, TimeUnit.SECONDS);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(threads).containsExactly(true);
    assertThat(calls).contains("next tx-async", "complete tx-async");
  }

  @Test
  void 包む口が投げたら_そのまま出る() {
    var thrown = new IllegalStateException("つなげない");

    assertThatThrownBy(() ->
            entry(1, true)
                .set(new Probe())
                .interactedBy(
                    ME,
                    recursive -> {
                      throw thrown;
                    }))
        .isSameAs(thrown);
    assertThat(calls).doesNotContain("next 文脈なし").noneMatch(call -> call.startsWith("complete"));
  }

  @Test
  void 包む口がrecursiveを呼ばずに戻ると_戻ったあとにIllegalStateException_completeは呼ばない() {
    var usecase = Countdown.Basics.システムは数を減らす(1).set(new Probe());

    assertThatThrownBy(() -> usecase.interactedBy(ME, recursive -> null))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("呼ばずに戻った");
    assertThat(calls).containsExactly("authorize");
    // 続きは流れていない
    assertThat(usecase.currentContext())
        .isEqualTo(Context.just(new Countdown.Basics.システムは数を減らす(1)));
  }

  @Test
  void 包む口がrecursiveを2回呼ぶと_2回めはrecursiveの中でIllegalStateException_包む側のfinallyを通り_completeは1回() {
    var results = new CopyOnWriteArrayList<InteractResult<?, ?>>();

    assertThatThrownBy(() ->
            Countdown.Basics.システムは数を減らす(1)
                .set(new Probe())
                .interactedBy(
                    ME,
                    recursive -> {
                      try {
                        results.add(recursive.get());
                        calls.add("2 回め");
                        return recursive.get();
                      } catch (IllegalStateException inWrapper) {
                        calls.add("包む口の中で例外");
                        throw inWrapper;
                      } finally {
                        calls.add("包む側の後始末");
                      }
                    }))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("2 回以上");
    assertThat(results).hasSize(1);
    assertThat(calls)
        .containsExactly(
            "authorize", "next 文脈なし", "next 文脈なし", "complete 文脈なし", "2 回め", "包む口の中で例外", "包む側の後始末");
  }

  @Test
  void 二回めの例外は包む口の中で出るので_包む口が捕まえて1回めの結果を返せば_そのまま返る() {
    var first = new CopyOnWriteArrayList<InteractResult<Countdown, ResponseDirective>>();

    var result =
        Countdown.Basics.システムは数を減らす(1)
            .set(new Probe())
            .interactedBy(
                ME,
                recursive -> {
                  first.add(recursive.get());
                  try {
                    recursive.get();
                  } catch (IllegalStateException again) {
                    calls.add("捕まえた");
                  }
                  return first.getFirst();
                });

    assertThat(result).isSameAs(first.getFirst());
    assertThat(calls).filteredOn(call -> call.startsWith("complete")).hasSize(1);
    assertThat(calls).contains("捕まえた");
  }

  @Test
  void 包む口は_recursiveを1回呼んだうえで_別の結果を返してよい() {
    var at = Instant.now();
    InteractResult<Countdown, ResponseDirective> own =
        new InteractResult.Failure<>(
            "own",
            "sample",
            "countdown",
            ME,
            List.of(),
            at,
            at,
            Duration.ZERO,
            new FailureReason.NotAuthorized());

    var result =
        Countdown.Basics.システムは数を減らす(1)
            .set(new Probe())
            .interactedBy(
                ME,
                recursive -> {
                  recursive.get();
                  return own;
                });

    assertThat(result).isSameAs(own);
    assertThat(calls).filteredOn(call -> call.startsWith("complete")).hasSize(1);
  }

  @Test
  void 非同期で_recursiveを呼ばずに戻ると_CompletableFutureがIllegalStateExceptionで終わる() {
    var future = Countdown.Basics.システムは数を減らす(1).set(new Probe()).interactedByAsync(ME, r -> null);

    assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
        .isInstanceOf(ExecutionException.class)
        .cause()
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("呼ばずに戻った");
    assertThat(calls).noneMatch(call -> call.startsWith("complete"));
  }

  @Test
  void 非同期で_recursiveを2回呼ぶと_CompletableFutureがIllegalStateExceptionで終わり_completeは1回() {
    var future =
        Countdown.Basics.システムは数を減らす(1)
            .set(new Probe())
            .interactedByAsync(
                ME,
                recursive -> {
                  recursive.get();
                  return recursive.get();
                });

    assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
        .isInstanceOf(ExecutionException.class)
        .cause()
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("2 回以上");
    assertThat(calls).filteredOn(call -> call.startsWith("complete")).hasSize(1);
  }

  @Test
  void 包む引数の無い形は_確かめに当たらず_completeは1回() {
    var result = Countdown.Basics.システムは数を減らす(1).set(new Probe()).interactedBy(ME);
    var asyncResult =
        assertThatCodeReturns(() ->
            Countdown.Basics.システムは数を減らす(1)
                .set(new Probe())
                .interactedByAsync(ME)
                .get(10, TimeUnit.SECONDS));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(asyncResult).isInstanceOf(InteractResult.Success.class);
    assertThat(calls).filteredOn(call -> call.startsWith("complete")).hasSize(2);
  }

  private static <T> T assertThatCodeReturns(java.util.concurrent.Callable<T> call) {
    try {
      return call.call();
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  @Test
  void 包む口はnullにできない() {
    assertThatThrownBy(() -> Countdown.Basics.システムは数を減らす(1).interactedBy(ME, null))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> Countdown.Basics.システムは数を減らす(1).interactedByAsync(ME, null))
        .isInstanceOf(NullPointerException.class);
  }
}
