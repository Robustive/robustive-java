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
import java.util.function.Function;

/**
 * 値を確かめて返す（sample.relay）の委譲。道具が毎回作る（手で直さない）。basics と alternatives に、同じ名前のシーン「システムは値を
 * 確かめる」がある。手で書くメソッドは、コースごとの interface（{@link Basics}、{@link Alternatives}、{@link Endpoints} と {@link
 * Unauthorized} の中も同じ）に入れるので、同じ名前でも、ぶつからない。{@link #next} は、シーンの型で、{@link #validateEntry} と {@link
 * #unauthorized} は、コースと名前の組で、手で書くクラス（{@link RelayBehavior}）の欄へ振り分ける
 */
public final class RelayDelegate implements ScenarioDelegate<Relay, ResponseDirective> {

  private static final String DOMAIN = Relay.FACTORY.domain();
  private static final String USECASE = Relay.FACTORY.usecase();

  /** basics のシーンの、手で書くメソッド。引数は、シーンの項目 */
  public interface Basics {

    /** basics: システムは値を確かめる */
    Context<Relay, ResponseDirective> システムは値を確かめる(long value) throws Exception;
  }

  /** alternatives のシーンの、手で書くメソッド。引数は、シーンの項目 */
  public interface Alternatives {

    /** alternatives: システムは値を確かめる */
    Context<Relay, ResponseDirective> システムは値を確かめる(long value) throws Exception;
  }

  /** 入口（外から来た、まだ確かめていない生の値から、始めのシーンを作る）。コースごと */
  public static final class Endpoints {

    /** basics の入口 */
    public interface Basics {

      /** 入口: basics.システムは値を確かめる */
      Context<Relay, ResponseDirective> システムは値を確かめる(RawValues raw) throws Exception;
    }

    /** alternatives の入口 */
    public interface Alternatives {

      /** 入口: alternatives.システムは値を確かめる */
      Context<Relay, ResponseDirective> システムは値を確かめる(RawValues raw) throws Exception;
    }

    /** basics の入口 */
    public final Basics basics;

    /** alternatives の入口 */
    public final Alternatives alternatives;

    public Endpoints(Basics basics, Alternatives alternatives) {
      this.basics = Objects.requireNonNull(basics, "basics");
      this.alternatives = Objects.requireNonNull(alternatives, "alternatives");
    }
  }

  /** 権限が無かったときの行き先（入口のあるシーンだけ）。コースごと。書かなければ {@code null}（行き先なし） */
  public static final class Unauthorized {

    /** basics の、権限が無かったときの行き先 */
    public interface Basics {

      /** 権限が無かったときの行き先: basics.システムは値を確かめる。既定は {@code null}（行き先なし） */
      default Context<Relay, ResponseDirective> システムは値を確かめる() throws Exception {
        return null;
      }
    }

    /** alternatives の、権限が無かったときの行き先 */
    public interface Alternatives {

      /** 権限が無かったときの行き先: alternatives.システムは値を確かめる。既定は {@code null}（行き先なし） */
      default Context<Relay, ResponseDirective> システムは値を確かめる() throws Exception {
        return null;
      }
    }

    /** basics の、権限が無かったときの行き先 */
    public final Basics basics;

    /** alternatives の、権限が無かったときの行き先 */
    public final Alternatives alternatives;

    public Unauthorized(Basics basics, Alternatives alternatives) {
      this.basics = Objects.requireNonNull(basics, "basics");
      this.alternatives = Objects.requireNonNull(alternatives, "alternatives");
    }
  }

  /** 手で書くクラスと、それを作ったアクター（1 つの欄で持ち、組を取り違えない） */
  private record Held(Actor actor, RelayBehavior behavior) {}

  private final Function<Actor, RelayBehavior> create;

  private volatile Held held;

  /**
   * @param create アクターから、手で書くクラスを作る（{@code actor -> new RelayBehavior(deps, actor)}）
   */
  public RelayDelegate(Function<Actor, RelayBehavior> create) {
    this.create = Objects.requireNonNull(create, "create");
  }

  /** 来たアクターの、手で書くクラス。持っているものを作ったアクターと、同じインスタンスでなければ、作り直す */
  private RelayBehavior of(Actor actor) {
    var h = held;
    if (h != null && h.actor() == actor) {
      return h.behavior();
    }
    var behavior = Objects.requireNonNull(create.apply(actor), "create が null を返した");
    held = new Held(actor, behavior);
    return behavior;
  }

  @Override
  public Context<Relay, ResponseDirective> next(Context<Relay, ResponseDirective> to, Actor actor)
      throws Exception {
    var b = of(actor);
    return switch (to.scene()) {
      case Relay.Basics.システムは値を確かめる(var value) -> b.basics.システムは値を確かめる(value);
      case Relay.Alternatives.システムは値を確かめる(var value) -> b.alternatives.システムは値を確かめる(value);
      case Relay.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  @Override
  public Context<Relay, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    var b = of(actor);
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" -> b.endpoints.basics.システムは値を確かめる(raw);
      case "alternatives/システムは値を確かめる" -> b.endpoints.alternatives.システムは値を確かめる(raw);
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 入口のあるシーンは、{@code unauthorized} の欄へ振り分ける。ほかは、行き先なし（{@code null}） */
  @Override
  public Context<Relay, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) throws Exception {
    var b = of(actor);
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" -> b.unauthorized.basics.システムは値を確かめる();
      case "alternatives/システムは値を確かめる" -> b.unauthorized.alternatives.システムは値を確かめる();
      default -> null;
    };
  }
}
