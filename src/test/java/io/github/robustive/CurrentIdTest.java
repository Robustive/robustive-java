package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** {@link Usecase#currentId()}: 流れている間だけ、振る舞いのどのメソッドからも、実行の id を読める。流れの外では投げる */
class CurrentIdTest {

  private static final String COUNT = "システムは数を減らす";
  private static final SampleActor.SignedIn ME = new SampleActor.SignedIn(new AccountId("a-1"));

  /** どこで、どの id を読んだか */
  private final List<String> read = new CopyOnWriteArrayList<>();

  private void record(String where) {
    read.add(where + "=" + Usecase.currentId());
  }

  /** どのメソッドでも、id を書き留める委譲 */
  private final class Reading extends ScenarioDelegateWrapper<Countdown, ResponseDirective> {
    boolean authorizeReturns = true;

    Reading() {
      super(new CountdownBehavior());
    }

    @Override
    public Context<Countdown, ResponseDirective> next(
        Context<Countdown, ResponseDirective> to, Actor actor) throws Exception {
      record("next");
      return super.next(to, actor);
    }

    @Override
    public Context<Countdown, ResponseDirective> validateEntry(
        Actor actor, String course, String sceneName, RawValues raw) throws Exception {
      record("validateEntry");
      return super.validateEntry(actor, course, sceneName, raw);
    }

    @Override
    public boolean authorize(
        Actor actor, String domain, String usecase, String course, String sceneName) {
      record("authorize");
      return authorizeReturns;
    }

    @Override
    public Context<Countdown, ResponseDirective> unauthorized(
        Actor actor, String course, String sceneName) {
      record("unauthorized");
      return Context.just(new Countdown.Goals.システムは数え終わったことを伝える());
    }

    @Override
    public void complete(InteractResult<Countdown, ResponseDirective> result) {
      record("complete");
    }
  }

  private static Usecase<Countdown, ResponseDirective> entry(long count) {
    return Countdown.FACTORY.usecaseFrom("basics", COUNT, RawValues.of(Map.of("count", count)));
  }

  @Test
  void 流れの外では_IllegalStateException() {
    assertThatThrownBy(Usecase::currentId).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void validateEntryとauthorizeとnextとcompleteから読め_流しているUsecaseのid() {
    var usecase = entry(0).set(new Reading());

    usecase.interactedBy(ME);

    var id = usecase.id();
    assertThat(read)
        .containsExactly("validateEntry=" + id, "authorize=" + id, "next=" + id, "complete=" + id);
  }

  @Test
  void unauthorizedと_表の関数からも読める() {
    var reading = new Reading();
    reading.authorizeReturns = false;
    var usecase =
        UsecaseFactory.<Countdown, ResponseDirective>of(
                "sample",
                "countdown",
                (actor, course, sceneName) -> {
                  record("canAuthorize");
                  return true;
                })
            .create(new Countdown.Basics.システムは数を減らす(1))
            .set(reading);

    usecase.interactedBy(ME);

    var id = usecase.id();
    assertThat(read)
        .containsExactly(
            "canAuthorize=" + id, "authorize=" + id, "unauthorized=" + id, "complete=" + id);
  }

  @Test
  void 流れが終わると_また読めない() {
    entry(0).set(new Reading()).interactedBy(ME);

    assertThatThrownBy(Usecase::currentId).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 非同期でも_仮想スレッドの中で読める() throws Exception {
    var usecase = entry(0).set(new Reading());

    usecase.interactedByAsync(ME).get(10, TimeUnit.SECONDS);

    var id = usecase.id();
    assertThat(read)
        .containsExactly("validateEntry=" + id, "authorize=" + id, "next=" + id, "complete=" + id);
    assertThatThrownBy(Usecase::currentId).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void progressでも読める() throws Exception {
    var usecase = entry(1).set(new Reading());

    usecase.progress(ME);
    usecase.progress(ME);

    var id = usecase.id();
    assertThat(read).containsExactly("validateEntry=" + id, "authorize=" + id, "next=" + id);
    assertThatThrownBy(Usecase::currentId).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void withIdで変えたidが読める() {
    var copy = entry(0).set(new Reading()).withId("given-id");

    copy.interactedBy(ME);

    assertThat(read).allSatisfy(entry -> assertThat(entry).endsWith("=given-id"));
  }

  @Test
  void 振る舞いの中で別のユースケースを流すと_その間は内側のid_戻ると外側のid() {
    var inner = Countdown.Basics.システムは数を減らす(0).set(new CountdownBehavior());
    var outer =
        Countdown.Basics.システムは数を減らす(0)
            .set((to, actor) -> {
              record("外の前");
              inner
                  .set(
                      new ScenarioDelegateWrapper<>(new CountdownBehavior()) {
                        @Override
                        public void complete(InteractResult<Countdown, ResponseDirective> result) {
                          record("内");
                        }
                      })
                  .interactedBy(actor);
              record("外の後");
              return Context.just(new Countdown.Goals.システムは数え終わったことを伝える());
            });

    outer.interactedBy(ME);

    assertThat(read).containsExactly("外の前=" + outer.id(), "内=" + inner.id(), "外の後=" + outer.id());
  }
}
