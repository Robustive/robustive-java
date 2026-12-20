package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

/** {@link Usecase#progress} と {@link Usecase#currentContext}: 1 歩ずつ進め、今のコンテキストを読む（Robustive-ts と同じ動き） */
class ProgressTest {

  private static final String COUNT = "システムは数を減らす";
  private static final SampleActor.SignedIn ME = new SampleActor.SignedIn(new AccountId("a-1"));
  private static final Context<Countdown, ResponseDirective> COUNTED =
      Context.just(new Countdown.Goals.システムは数え終わったことを伝える());

  private final List<String> calls = new CopyOnWriteArrayList<>();

  /** 書き留める委譲 */
  private final class Probe extends ScenarioDelegateWrapper<Countdown, ResponseDirective> {
    boolean authorizeReturns = true;
    Context<Countdown, ResponseDirective> unauthorizedReturns;
    Context<Countdown, ResponseDirective> entryReturns;
    Exception throwsFromNext;

    Probe() {
      super(new CountdownBehavior());
    }

    @Override
    public Context<Countdown, ResponseDirective> next(
        Context<Countdown, ResponseDirective> to, Actor actor) throws Exception {
      calls.add("next");
      if (throwsFromNext != null) {
        throw throwsFromNext;
      }
      return super.next(to, actor);
    }

    @Override
    public Context<Countdown, ResponseDirective> validateEntry(
        Actor actor, String course, String sceneName, RawValues raw) throws Exception {
      calls.add("entry");
      return entryReturns != null
          ? entryReturns
          : super.validateEntry(actor, course, sceneName, raw);
    }

    @Override
    public boolean authorize(
        Actor actor, String domain, String usecase, String course, String sceneName) {
      calls.add("authorize " + course + "/" + sceneName);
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
      calls.add("complete");
    }
  }

  private UsecaseFactory<Countdown, ResponseDirective> factory(boolean table) {
    return UsecaseFactory.of(
        "sample",
        "countdown",
        (actor, course, sceneName) -> {
          calls.add("canAuthorize " + course + "/" + sceneName);
          return table;
        });
  }

  private static Context<Countdown, ResponseDirective> counting(long count) {
    return Context.just(new Countdown.Basics.システムは数を減らす(count));
  }

  @Test
  void 作った直後のcurrentContextは_始めのシーン() {
    var usecase = Countdown.Basics.システムは数を減らす(3);

    assertThat(usecase.currentContext()).isEqualTo(counting(3));
  }

  @Test
  void 入口から作った直後のcurrentContextは_IllegalStateException() {
    var usecase = Countdown.FACTORY.usecaseFrom("basics", COUNT, RawValues.empty());

    assertThatThrownBy(usecase::currentContext).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void progressは1歩だけ進め_進んだ先を返し_currentContextも進む_completeは呼ばない() throws Exception {
    var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(2)).set(new Probe());

    assertThat(usecase.progress(ME)).isEqualTo(counting(1));
    assertThat(usecase.currentContext()).isEqualTo(counting(1));
    assertThat(usecase.progress(ME)).isEqualTo(counting(0));
    assertThat(usecase.progress(ME)).isEqualTo(COUNTED);
    assertThat(usecase.currentContext()).isEqualTo(COUNTED);
    assertThat(calls)
        .containsExactly(
            "canAuthorize basics/" + COUNT,
            "authorize basics/" + COUNT,
            "next",
            "authorize basics/" + COUNT,
            "next",
            "authorize basics/" + COUNT,
            "next");
  }

  @Test
  void 表は初めの1歩でだけ引き_振る舞いのauthorizeはprogressのたびに呼ぶ() throws Exception {
    var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(3)).set(new Probe());

    usecase.progress(ME);
    usecase.progress(ME);
    usecase.progress(ME);

    assertThat(calls).filteredOn(call -> call.startsWith("canAuthorize")).hasSize(1);
    assertThat(calls).filteredOn(call -> call.startsWith("authorize")).hasSize(3);
  }

  @Test
  void 進んだあとのauthorizeとunauthorizedには_今のコンテキストのコースとシーンの名前が渡る() throws Exception {
    var refuse = new java.util.concurrent.atomic.AtomicBoolean();
    var usecase =
        factory(true)
            .create(new Countdown.Basics.システムは数を減らす(1))
            .set(
                new ScenarioDelegateWrapper<>(new CountdownBehavior()) {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to, Actor actor) {
                    calls.add("next");
                    return Context.just(new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(1));
                  }

                  @Override
                  public boolean authorize(
                      Actor actor, String domain, String usecase, String course, String sceneName) {
                    calls.add("authorize " + course + "/" + sceneName);
                    return !refuse.get();
                  }

                  @Override
                  public Context<Countdown, ResponseDirective> unauthorized(
                      Actor actor, String course, String sceneName) {
                    calls.add("unauthorized " + course + "/" + sceneName);
                    return COUNTED;
                  }
                });

    usecase.progress(ME);
    refuse.set(true);
    assertThat(usecase.progress(ME)).isSameAs(COUNTED);

    assertThat(calls)
        .containsExactly(
            "canAuthorize basics/" + COUNT,
            "authorize basics/" + COUNT,
            "next",
            "authorize alternatives/不吉な数の場合_システムは数えるのをやめる",
            "unauthorized alternatives/不吉な数の場合_システムは数えるのをやめる");
  }

  @Test
  void progressは上限に数えない() {
    UsecaseTest.withStepLimit(
        1,
        () -> {
          try {
            var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(3)).set(new Probe());
            usecase.progress(ME);
            usecase.progress(ME);
            usecase.progress(ME);
            assertThat(usecase.currentContext()).isEqualTo(counting(0));
            // 続きは 1 歩でゴールに着くので、上限 1 に収まる
            assertThat(usecase.interactedBy(ME)).isInstanceOf(InteractResult.Success.class);
          } catch (Exception e) {
            throw new AssertionError(e);
          }
        });
  }

  @Test
  void 断られたら_unauthorizedのゴールに進み_それを返す() throws Exception {
    var probe = new Probe();
    probe.unauthorizedReturns = COUNTED;
    var usecase = factory(false).create(new Countdown.Basics.システムは数を減らす(2)).set(probe);

    assertThat(usecase.progress(ME)).isSameAs(COUNTED);
    assertThat(usecase.currentContext()).isSameAs(COUNTED);
    assertThat(calls).containsExactly("canAuthorize basics/" + COUNT, "unauthorized");
    // ゴールに着いたので、もう進めない
    assertThatThrownBy(() -> usecase.progress(ME)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 断られて_ゴールが無ければ_ActorNotAuthorizedを投げ_進まない() {
    var probe = new Probe();
    probe.authorizeReturns = false;
    var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(2)).set(probe);

    assertThatThrownBy(() -> usecase.progress(ME))
        .isInstanceOfSatisfying(
            ActorNotAuthorized.class,
            error -> {
              assertThat(error.domain()).isEqualTo("sample");
              assertThat(error.usecase()).isEqualTo("countdown");
              assertThat(error.actor()).isSameAs(ME);
            });
    assertThat(usecase.currentContext()).isEqualTo(counting(2));

    // goals でないシーンを返しても、同じ
    probe.unauthorizedReturns = counting(0);
    assertThatThrownBy(() -> usecase.progress(ME)).isInstanceOf(ActorNotAuthorized.class);
    // interactedBy は、投げずに、失敗の結果
    probe.unauthorizedReturns = null;
    assertThat(((InteractResult.Failure<?, ?>) usecase.interactedBy(ME)).reason())
        .isEqualTo(new FailureReason.NotAuthorized());
  }

  @Test
  void 終わりのシーンで呼ぶと_IllegalStateException() {
    var goal = Countdown.Goals.システムは数え終わったことを伝える().set(new Probe());
    var directed =
        factory(true)
            .create(new Countdown.Basics.システムは数を減らす(13))
            .set(
                new ScenarioDelegateWrapper<>(new CountdownBehavior()) {
                  @Override
                  public Context<Countdown, ResponseDirective> next(
                      Context<Countdown, ResponseDirective> to, Actor actor) {
                    return Context.withDirective(
                        new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(13),
                        new ResponseDirective.responseWith(409));
                  }
                });

    assertThatThrownBy(() -> goal.progress(ME)).isInstanceOf(IllegalStateException.class);
    assertThat(calls).isEmpty();
    assertThatCodeRuns(() -> directed.progress(ME));
    assertThatThrownBy(() -> directed.progress(ME)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 入口から作ったとき_初めのprogressは入口だけ_権限の確かめはその次の1歩() throws Exception {
    var usecase =
        factory(true)
            .usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", 2)))
            .set(new Probe());

    assertThat(usecase.progress(ME)).isEqualTo(counting(2));
    assertThat(calls).containsExactly("entry");
    assertThat(usecase.currentContext()).isEqualTo(counting(2));

    assertThat(usecase.progress(ME)).isEqualTo(counting(1));
    assertThat(calls)
        .containsExactly(
            "entry", "canAuthorize basics/" + COUNT, "authorize basics/" + COUNT, "next");
  }

  @Test
  void 入口が終わりのシーンを返したら_権限は確かめず_終わったのでprogressもinteractedByも投げる() throws Exception {
    var probe = new Probe();
    probe.entryReturns = COUNTED;
    var usecase =
        factory(false).usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", 2))).set(probe);

    assertThat(usecase.progress(ME)).isSameAs(COUNTED);
    assertThatThrownBy(() -> usecase.progress(ME)).isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> usecase.interactedBy(ME)).isInstanceOf(IllegalStateException.class);
    assertThat(calls).containsExactly("entry");
  }

  @Test
  void progressのあとinteractedByは_今のコンテキストから続け_表は引かず_authorizeはもう1回() throws Exception {
    var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(3)).set(new Probe());

    usecase.progress(ME);
    var result = usecase.interactedBy(ME);

    assertThat(result.performedScenario())
        .containsExactly(counting(2), counting(1), counting(0), COUNTED);
    assertThat(calls).filteredOn(call -> call.startsWith("canAuthorize")).hasSize(1);
    assertThat(calls).filteredOn(call -> call.startsWith("authorize")).hasSize(2);
    assertThat(calls).filteredOn("complete"::equals).hasSize(1);
    assertThat(usecase.currentContext()).isEqualTo(COUNTED);
  }

  @Test
  void 続きを別のアクターで流すと_authorizeが呼ばれて断られ_unauthorizedに訊く() throws Exception {
    var usecase =
        factory(true)
            .create(new Countdown.Basics.システムは数を減らす(3))
            .set(
                new ScenarioDelegateWrapper<>(new Probe()) {
                  @Override
                  public boolean authorize(
                      Actor actor, String domain, String usecase, String course, String sceneName) {
                    calls.add("authorize " + actor.kind());
                    return actor == ME;
                  }
                });
    usecase.progress(ME);

    var guest = new SampleActor.Guest(new AccountId("a-2"));
    var result = usecase.interactedBy(guest);

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isEqualTo(new FailureReason.NotAuthorized());
    assertThat(result.performedScenario()).containsExactly(counting(2));
    assertThat(calls)
        .containsExactly(
            "canAuthorize basics/" + COUNT,
            "authorize MEMBER",
            "next",
            "authorize GUEST",
            "unauthorized",
            "complete");
    // 表は、別のアクターでも、もう引かない
    assertThat(calls).filteredOn(call -> call.startsWith("canAuthorize")).hasSize(1);
  }

  @Test
  void interactedByで断られて失敗したあとは_まだ進んでいないので_次も権限を確かめる() {
    var probe = new Probe();
    probe.authorizeReturns = false;
    var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(1)).set(probe);

    usecase.interactedBy(ME);
    probe.authorizeReturns = true;
    var second = usecase.interactedBy(ME);

    assertThat(second).isInstanceOf(InteractResult.Success.class);
    assertThat(calls).filteredOn(call -> call.startsWith("authorize")).hasSize(2);
  }

  @Test
  void 失敗は例外で出る_振る舞いが投げたものをそのまま() {
    var probe = new Probe();
    var thrown = new IOException("つなげない");
    probe.throwsFromNext = thrown;
    var usecase = factory(true).create(new Countdown.Basics.システムは数を減らす(1)).set(probe);

    assertThatThrownBy(() -> usecase.progress(ME)).isSameAs(thrown);

    var notYet = new NotImplementedYet("sample.countdown.basics." + COUNT);
    probe.throwsFromNext = notYet;
    assertThatThrownBy(() -> usecase.progress(ME)).isSameAs(notYet);

    var returningNull = Countdown.Basics.システムは数を減らす(1).set((to, actor) -> null);
    assertThatThrownBy(() -> returningNull.progress(ME))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("sample.countdown.basics." + COUNT);

    var noDelegate = Countdown.Basics.システムは数を減らす(1);
    assertThatThrownBy(() -> noDelegate.progress(ME)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void withIdの写しは_もとが進んでいても_始めから() throws Exception {
    var original = factory(true).create(new Countdown.Basics.システムは数を減らす(2)).set(new Probe());
    original.progress(ME);

    var copy = original.withId("given");

    assertThat(original.currentContext()).isEqualTo(counting(1));
    assertThat(copy.currentContext()).isEqualTo(counting(2));
    // 写しは、権限もまだ確かめていない
    calls.clear();
    copy.progress(ME);
    assertThat(calls).first().asString().startsWith("canAuthorize");
  }

  private static void assertThatCodeRuns(ThrowingRunnable run) {
    try {
      run.run();
    } catch (Exception e) {
      throw new AssertionError(e);
    }
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run() throws Exception;
  }
}
