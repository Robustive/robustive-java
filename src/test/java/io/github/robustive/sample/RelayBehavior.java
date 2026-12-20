package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.Usecase;
import io.github.robustive.sample.RelayUsecase.Relay;

/**
 * 試験の見本: 値を確かめて返す。シーンは、コースと名前の組で振り分ける（同じ名前のシーンが、basics と alternatives にある）。入口も、
 * コースと名前の組で振り分ける。枠と手書きを分けずに、1 つで書いた（仕組みの試験のためだけ）
 */
public final class RelayBehavior implements ScenarioDelegate<Relay, ResponseDirective> {

  @Override
  public Context<Relay, ResponseDirective> next(Context<Relay, ResponseDirective> to, Actor actor) {
    return switch (to.scene()) {
      case Relay.Basics.システムは値を確かめる(long value) when value < 0 ->
          Context.just(new Relay.Alternatives.システムは値を確かめる(-value));
      case Relay.Basics.システムは値を確かめる(long value) -> Context.just(new Relay.Goals.システムは値を返す(value));
      case Relay.Alternatives.システムは値を確かめる(long value) ->
          Context.just(new Relay.Goals.システムは直した値を返す(value));
      case Relay.Goals g -> throw new IllegalStateException("goals は流さない");
    };
  }

  @Override
  public Context<Relay, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) {
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" -> Context.just(new Relay.Basics.システムは値を確かめる(valueOf(raw)));
      case "alternatives/システムは値を確かめる" ->
          Context.just(new Relay.Alternatives.システムは値を確かめる(valueOf(raw)));
      default ->
          throw new SceneNotFound(
              Usecase.entryPathOf(
                  Relay.FACTORY.domain(), Relay.FACTORY.usecase(), course, sceneName));
    };
  }

  private static long valueOf(RawValues raw) {
    return raw.integer("value").orElseThrow(() -> new IllegalArgumentException("value は整数"));
  }
}
