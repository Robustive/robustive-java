package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsSkeleton;
import io.github.robustive.sample.R;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** {@link Usecase#interactedByAsync}: 新しい仮想スレッドで流し、結果は同期のときと同じ */
class UsecaseAsyncTest {

  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final long WAIT_SECONDS = 10;

  private final R R = new R();
  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  /** 時刻と、かかった時間のほかは、同じ */
  private static void assertSameOutcome(
      InteractResult<?, ?> actual, InteractResult<?, ?> expected) {
    assertThat(actual.getClass()).isEqualTo(expected.getClass());
    assertThat(actual.id()).isEqualTo(expected.id());
    assertThat(actual.domain()).isEqualTo(expected.domain());
    assertThat(actual.usecase()).isEqualTo(expected.usecase());
    assertThat(actual.actor()).isSameAs(expected.actor());
    assertThat(actual.performedScenario()).isEqualTo(expected.performedScenario());
    if (actual instanceof InteractResult.Failure<?, ?> failure) {
      assertThat(failure.reason().getClass())
          .isEqualTo(((InteractResult.Failure<?, ?>) expected).reason().getClass());
    }
  }

  @Test
  void 成功の結果は_同期のときと同じ() throws Exception {
    var usecase =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE)));

    var expected = usecase.interactedBy(actor);
    var actual = usecase.interactedByAsync(actor).get(WAIT_SECONDS, TimeUnit.SECONDS);

    assertThat(actual).isInstanceOf(InteractResult.Success.class);
    assertThat(actual).isNotSameAs(expected);
    assertSameOutcome(actual, expected);
  }

  @Test
  void 失敗の結果も_投げずに_同期のときと同じ() throws Exception {
    var usecase =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListConversationsSkeleton());

    var expected = usecase.interactedBy(actor);
    var future = usecase.interactedByAsync(actor);
    var actual = future.get(WAIT_SECONDS, TimeUnit.SECONDS);

    assertThat(future.isCompletedExceptionally()).isFalse();
    assertThat(((InteractResult.Failure<?, ?>) actual).reason())
        .isInstanceOf(FailureReason.NotImplementedYet.class);
    assertSameOutcome(actual, expected);
  }

  @Test
  void 呼んだスレッドと違う_仮想スレッドで_振る舞いが流れる() throws Exception {
    var caller = Thread.currentThread();
    var ran = new AtomicReference<Thread>();
    var virtual = new AtomicReference<Boolean>();
    var behavior = new CountdownBehavior();

    var result =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(1)
            .set((to, actor, scenario) -> {
              ran.set(Thread.currentThread());
              virtual.set(Thread.currentThread().isVirtual());
              return behavior.next(to, actor, scenario);
            })
            .interactedByAsync(actor)
            .get(WAIT_SECONDS, TimeUnit.SECONDS);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(ran.get()).isNotNull().isNotSameAs(caller);
    assertThat(virtual.get()).isTrue();
  }

  @Test
  void すぐに戻り_振る舞いが終わる前に_結果は未完了() throws Exception {
    var release = new CountDownLatch(1);
    var entered = new CountDownLatch(1);
    var usecase =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(0)
            .set((to, actor, scenario) -> {
              entered.countDown();
              // その場で流れていると、ここで待ち切って（時間切れで）進む
              release.await(2, TimeUnit.SECONDS);
              return scenario.just(new Countdown.システムは数え終わったことを伝える());
            });

    var future = usecase.interactedByAsync(actor);

    assertThat(future).isNotDone();
    assertThat(entered.await(WAIT_SECONDS, TimeUnit.SECONDS)).isTrue();
    release.countDown();
    assertThat(future.get(WAIT_SECONDS, TimeUnit.SECONDS))
        .isInstanceOf(InteractResult.Success.class);
  }

  /** 振る舞いが投げる Error（試験のためだけ） */
  static final class Boom extends Error {
    Boom() {
      super("試験の Error");
    }
  }

  @Test
  void 振る舞いがErrorを投げると_そのErrorで完了し_completeは呼ばない() {
    var boom = new Boom();
    var completes = new AtomicInteger();
    var future =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(1)
            .set(
                new ScenarioDelegate<Countdown, ResponseDirective>() {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to,
                      Actor actor,
                      Scenario<Countdown, ResponseDirective> scenario) {
                    throw boom;
                  }

                  @Override
                  public void complete(InteractResult<Countdown, ResponseDirective> result) {
                    completes.incrementAndGet();
                  }
                })
            .interactedByAsync(actor);

    assertThatThrownBy(() -> future.get(WAIT_SECONDS, TimeUnit.SECONDS))
        .isInstanceOf(ExecutionException.class)
        .cause()
        .isSameAs(boom);
    assertThat(future.isCompletedExceptionally()).isTrue();
    assertThat(completes).hasValue(0);
  }

  @Test
  void completeが投げると_その例外で完了する() {
    var thrown = new IllegalStateException("ログに書けない");
    var future =
        R.sample
            .countdown
            .basics
            .システムは数を減らす(0)
            .set(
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
                    throw thrown;
                  }
                })
            .interactedByAsync(actor);

    assertThatThrownBy(() -> future.get(WAIT_SECONDS, TimeUnit.SECONDS))
        .isInstanceOf(ExecutionException.class)
        .cause()
        .isSameAs(thrown);
  }
}
