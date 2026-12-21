// 試験の見本（生成物の形に揃えて、手で書いたもの）。コースをまたいで、同じ名前のシーンを置く（D-37）
package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.Usecase;
import io.github.robustive.sample.RelayUsecase.Relay;
import java.util.Objects;

/**
 * 値を確かめて返す（sample.relay）の、振る舞いの枠。basics と alternatives に、同じ名前のシーン「システムは値を確かめる」がある。手で書く
 * メソッドは、コースごとの入れ子の interface（{@link Basics}、{@link Alternatives}）に入れるので、同じ名前でも、ぶつからない。{@link
 * #next}、{@link #validateEntry}、{@link #unauthorized} は、コースと名前の組で、入れ子へ振り分ける
 */
public abstract class RelayBehaviorBase implements ScenarioDelegate<Relay, ResponseDirective> {

  private static final String DOMAIN = Relay.FACTORY.domain();
  private static final String USECASE = Relay.FACTORY.usecase();

  /** basics のシーンの、手で書くメソッド */
  public interface Basics {

    /** basics: システムは値を確かめる */
    Context<Relay, ResponseDirective> システムは値を確かめる(Relay.Basics.システムは値を確かめる scene, Actor actor)
        throws Exception;

    /** 入口: basics.システムは値を確かめる */
    Context<Relay, ResponseDirective> 入口_システムは値を確かめる(Actor actor, RawValues raw) throws Exception;

    /** 権限が無かったときの行き先: basics.システムは値を確かめる。既定は {@code null}（行き先なし） */
    default Context<Relay, ResponseDirective> 権限なし_システムは値を確かめる(Actor actor) throws Exception {
      return null;
    }
  }

  /** alternatives のシーンの、手で書くメソッド */
  public interface Alternatives {

    /** alternatives: システムは値を確かめる */
    Context<Relay, ResponseDirective> システムは値を確かめる(Relay.Alternatives.システムは値を確かめる scene, Actor actor)
        throws Exception;

    /** 入口: alternatives.システムは値を確かめる */
    Context<Relay, ResponseDirective> 入口_システムは値を確かめる(Actor actor, RawValues raw) throws Exception;

    /** 権限が無かったときの行き先: alternatives.システムは値を確かめる。既定は {@code null}（行き先なし） */
    default Context<Relay, ResponseDirective> 権限なし_システムは値を確かめる(Actor actor) throws Exception {
      return null;
    }
  }

  /** basics のシーンの振る舞い */
  public final Basics basics;

  /** alternatives のシーンの振る舞い */
  public final Alternatives alternatives;

  protected RelayBehaviorBase(Basics basics, Alternatives alternatives) {
    this.basics = Objects.requireNonNull(basics, "basics");
    this.alternatives = Objects.requireNonNull(alternatives, "alternatives");
  }

  @Override
  public final Context<Relay, ResponseDirective> next(
      Context<Relay, ResponseDirective> to, Actor actor) throws Exception {
    return switch (to.scene()) {
      case Relay.Basics.システムは値を確かめる s -> basics.システムは値を確かめる(s, actor);
      case Relay.Alternatives.システムは値を確かめる s -> alternatives.システムは値を確かめる(s, actor);
      case Relay.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  @Override
  public final Context<Relay, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" -> basics.入口_システムは値を確かめる(actor, raw);
      case "alternatives/システムは値を確かめる" -> alternatives.入口_システムは値を確かめる(actor, raw);
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 入口のあるシーンは、入れ子の {@code 権限なし_<シーン>} へ振り分ける。ほかは、行き先なし（{@code null}） */
  @Override
  public final Context<Relay, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" -> basics.権限なし_システムは値を確かめる(actor);
      case "alternatives/システムは値を確かめる" -> alternatives.権限なし_システムは値を確かめる(actor);
      default -> null;
    };
  }

  protected static Context<Relay, ResponseDirective> just(Relay scene) {
    return Context.just(scene);
  }
}
