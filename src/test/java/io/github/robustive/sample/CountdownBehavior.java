package io.github.robustive.sample;

import io.github.robustive.Choreography;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.SceneNotFound;
import io.github.robustive.Usecase;

/**
 * 試験の見本: 数を数える。0 でゴール。13 は、別の流れのシーンに、指示を添えて止まる。負の数は、0 に着かずに回り続ける（上限を試す）。
 * 枠と手書きを分けずに、1 つで書いた（仕組みの試験のためだけ）。
 */
public final class CountdownBehavior implements Choreography<Countdown, ResponseDirective> {

  private int calls;

  /** 振る舞いを呼んだ回数 */
  public int calls() {
    return calls;
  }

  @Override
  public Usecase usecase() {
    return Countdown.USECASE;
  }

  @Override
  public Context<Countdown, ResponseDirective> next(Countdown scene) {
    calls++;
    return switch (scene) {
      case Countdown.システムは数を減らす(long count) when count == 0 ->
          Context.just(new Countdown.システムは数え終わったことを伝える());
      case Countdown.システムは数を減らす(long count) when count == 13 ->
          Context.withDirective(
              new Countdown.不吉な数の場合_システムは数えるのをやめる(count), new ResponseDirective.responseWith(409));
      case Countdown.システムは数を減らす(long count) -> Context.just(new Countdown.システムは数を減らす(count - 1));
      case Countdown.不吉な数の場合_システムは数えるのをやめる s -> throw new IllegalStateException("指示で止まるので、呼ばれない");
      case Countdown.Goals g -> throw new IllegalStateException("goals は流さない");
    };
  }

  @Override
  public Context<Countdown, ResponseDirective> entry(
      String course, String sceneName, RawValues raw) {
    calls++;
    return switch (course + "/" + sceneName) {
      case "basics/システムは数を減らす" ->
          raw.integer("count")
              .<Context<Countdown, ResponseDirective>>map(
                  count -> Context.just(new Countdown.システムは数を減らす(count)))
              .orElseThrow(() -> new IllegalArgumentException("count は整数"));
      default -> throw new SceneNotFound(usecase().entryPathOf(course, sceneName));
    };
  }
}
