package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.sample.RelayUsecase.Relay;

/**
 * 試験の見本（手書きの所）: 値を確かめて返す。basics と alternatives に、同じ名前のシーン「システムは値を確かめる」があり、コースごとの
 * 入れ子のクラスに、同じ名前のメソッドを書く（ぶつからない）。権限が無いときの行き先は、書かない（既定の {@code null}）
 */
public final class RelayBehavior extends RelayBehaviorBase {

  public RelayBehavior() {
    super(new Basics(), new Alternatives());
  }

  /** basics のシーン: 負の数を受けると、符号を変えて、alternatives の同じ名前のシーンへ進む */
  static final class Basics implements RelayBehaviorBase.Basics {

    @Override
    public Context<Relay, ResponseDirective> システムは値を確かめる(
        Relay.Basics.システムは値を確かめる scene, Actor actor) {
      if (scene.value() < 0) {
        return just(new Relay.Alternatives.システムは値を確かめる(-scene.value()));
      }
      return just(new Relay.Goals.システムは値を返す(scene.value()));
    }

    @Override
    public Context<Relay, ResponseDirective> 入口_システムは値を確かめる(Actor actor, RawValues raw) {
      return just(new Relay.Basics.システムは値を確かめる(valueOf(raw)));
    }
  }

  /** alternatives のシーン: 直した値を返す */
  static final class Alternatives implements RelayBehaviorBase.Alternatives {

    @Override
    public Context<Relay, ResponseDirective> システムは値を確かめる(
        Relay.Alternatives.システムは値を確かめる scene, Actor actor) {
      return just(new Relay.Goals.システムは直した値を返す(scene.value()));
    }

    @Override
    public Context<Relay, ResponseDirective> 入口_システムは値を確かめる(Actor actor, RawValues raw) {
      return just(new Relay.Alternatives.システムは値を確かめる(valueOf(raw)));
    }
  }

  private static long valueOf(RawValues raw) {
    return raw.integer("value").orElseThrow(() -> new IllegalArgumentException("value は整数"));
  }
}
