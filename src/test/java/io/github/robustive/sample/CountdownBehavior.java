package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.Usecase;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 試験の見本: 数を数える。0 でゴール。13 は、別の流れのシーンに、指示を添えて止まる。負の数は、0 に着かずに回り続ける（上限を試す）。
 * 枠と手書きを分けずに、1 つで書いた（仕組みの試験のためだけ）。権限は、委譲の既定（だれでも可）。
 */
public final class CountdownBehavior implements ScenarioDelegate<Countdown, ResponseDirective> {

  private final AtomicInteger calls = new AtomicInteger();

  /** 振る舞い（入口を含む）を呼んだ回数 */
  public int calls() {
    return calls.get();
  }

  @Override
  public Context<Countdown, ResponseDirective> next(
      Context<Countdown, ResponseDirective> to, Actor actor) {
    calls.incrementAndGet();
    return switch (to.scene()) {
      case Countdown.Basics.システムは数を減らす(long count) when count == 0 ->
          Context.just(new Countdown.Goals.システムは数え終わったことを伝える());
      case Countdown.Basics.システムは数を減らす(long count) when count == 13 ->
          Context.withDirective(
              new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(count),
              new ResponseDirective.responseWith(409));
      case Countdown.Basics.システムは数を減らす(long count) ->
          Context.just(new Countdown.Basics.システムは数を減らす(count - 1));
      case Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる s ->
          throw new IllegalStateException("指示で止まるので、呼ばれない");
      case Countdown.Goals g -> throw new IllegalStateException("goals は流さない");
    };
  }

  @Override
  public Context<Countdown, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) {
    calls.incrementAndGet();
    return switch (course + "." + sceneName) {
      case "basics.システムは数を減らす" ->
          raw.integer("count")
              .map(count ->
                  Context.<Countdown, ResponseDirective>just(
                      new Countdown.Basics.システムは数を減らす(count)))
              .orElseThrow(() -> new IllegalArgumentException("count は整数"));
      default ->
          throw new SceneNotFound(
              Usecase.entryPathOf(
                  Countdown.FACTORY.domain(), Countdown.FACTORY.usecase(), course, sceneName));
    };
  }
}
