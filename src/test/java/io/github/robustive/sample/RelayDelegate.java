// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
// コースをまたいで、同じ名前のシーンを置く（D-37）。雛形の道具は、まだ、これを止める（作らない）。この形は、同じ決まりを当てて書いたもの
package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.Usecase;
import io.github.robustive.sample.RelayUsecase.Relay;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * 値を確かめて返す（sample.relay）の、バックエンドの振る舞いをつなぐ（実行の仕組みの {@code ScenarioDelegate}）。
 * 手で書く {@code RelayBehavior} の欄を、名前でじかに読んで、シーンと入口と権限の行き先を振り分ける。
 * 手で書くクラスは、アクターが同じ（同じインスタンス）あいだ、1 つを使い回す。
 * 入口は、入口の型（{@code RelayEndpoints}）にあるシーン。
 */
public final class RelayDelegate implements ScenarioDelegate<Relay, ResponseDirective> {
  private static final String DOMAIN = Relay.FACTORY.domain();
  private static final String USECASE = Relay.FACTORY.usecase();

  /** basics の、バックエンドのシーン（引数は、シーンの項目） */
  public interface Basics {
    /** basics: システムは値を確かめる */
    Context<Relay, ResponseDirective> システムは値を確かめる(long value) throws Exception;
  }

  /** alternatives の、バックエンドのシーン（引数は、シーンの項目） */
  public interface Alternatives {
    /** alternatives: システムは値を確かめる */
    Context<Relay, ResponseDirective> システムは値を確かめる(long value) throws Exception;
  }

  /**
   * 入口（外から来た、まだ確かめていない値から、始めのシーンを作る）。コースごと。
   * 入口は、来た値の形のチェックだけ（アクターも口の束も使わない。規約の決まり 9）。
   */
  public static final class Endpoints {

    /** basics の入口 */
    public interface Basics {
      /** 入口: basics.システムは値を確かめる。本文は、まだ確かめていない値（読み手で、項目ごとに読む） */
      Context<Relay, ResponseDirective> システムは値を確かめる(入口の値_システムは値を確かめる raw) throws Exception;

      /**
       * 入口 basics.システムは値を確かめる の値の読み手（入口の型 {@code RelayEndpoints} の項目ごとのメソッド）。
       * どれも、まだ確かめていない値を返す: 文字、数、真偽の項目は、型が合わなければ空。そのほかの型の項目は、生の値のまま。
       * 形の確かめは、手書きの入口が行う。
       */
      final class 入口の値_システムは値を確かめる {

        private final RawValues raw;

        /** 同じパッケージ（振る舞いをつなぐクラスと、試験）から作る */
        入口の値_システムは値を確かめる(RawValues raw) {
          this.raw = Objects.requireNonNull(raw, "raw");
        }

        /** value: 整数の数で、long に収まるなら、その値 */
        public Optional<Long> value() {
          return raw.integer("value");
        }

        /** value があるか（値が null でも、ある） */
        public boolean has_value() {
          return raw.has("value");
        }

        /** value があって、値が null か */
        public boolean isNull_value() {
          return raw.isNull("value");
        }
      }
    }

    /** alternatives の入口 */
    public interface Alternatives {
      /** 入口: alternatives.システムは値を確かめる。本文は、まだ確かめていない値（読み手で、項目ごとに読む） */
      Context<Relay, ResponseDirective> システムは値を確かめる(入口の値_システムは値を確かめる raw) throws Exception;

      /**
       * 入口 alternatives.システムは値を確かめる の値の読み手（入口の型 {@code RelayEndpoints} の項目ごとのメソッド）。
       * どれも、まだ確かめていない値を返す: 文字、数、真偽の項目は、型が合わなければ空。そのほかの型の項目は、生の値のまま。
       * 形の確かめは、手書きの入口が行う。
       */
      final class 入口の値_システムは値を確かめる {

        private final RawValues raw;

        /** 同じパッケージ（振る舞いをつなぐクラスと、試験）から作る */
        入口の値_システムは値を確かめる(RawValues raw) {
          this.raw = Objects.requireNonNull(raw, "raw");
        }

        /** value: 整数の数で、long に収まるなら、その値 */
        public Optional<Long> value() {
          return raw.integer("value");
        }

        /** value があるか（値が null でも、ある） */
        public boolean has_value() {
          return raw.has("value");
        }

        /** value があって、値が null か */
        public boolean isNull_value() {
          return raw.isNull("value");
        }
      }
    }

    public final Basics basics;

    public final Alternatives alternatives;

    public Endpoints(Basics basics, Alternatives alternatives) {
      this.basics = Objects.requireNonNull(basics, "basics");
      this.alternatives = Objects.requireNonNull(alternatives, "alternatives");
    }
  }

  /** 権限で断られたときの行き先（入口のあるシーンだけ）。コースごと。書かなければ {@code null}（行き先なし） */
  public static final class Unauthorized {

    /** basics の、権限で断られたときの行き先 */
    public interface Basics {
      /** 行き先: basics.システムは値を確かめる。既定は {@code null}（行き先なし） */
      default Context<Relay, ResponseDirective> システムは値を確かめる() throws Exception {
        return null;
      }
    }

    /** alternatives の、権限で断られたときの行き先 */
    public interface Alternatives {
      /** 行き先: alternatives.システムは値を確かめる。既定は {@code null}（行き先なし） */
      default Context<Relay, ResponseDirective> システムは値を確かめる() throws Exception {
        return null;
      }
    }

    public final Basics basics;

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

  /** @param create アクターから、手で書くクラスを作る（{@code actor -> new RelayBehavior(deps, actor)}） */
  public RelayDelegate(Function<Actor, RelayBehavior> create) {
    this.create = Objects.requireNonNull(create, "create");
  }

  /** 来たアクターの、手で書くクラス。持っているものを作ったアクターと、同じインスタンスでなければ、作り直す */
  private RelayBehavior of(Actor actor) {
    Held current = held;
    if (current == null || current.actor() != actor) {
      current = new Held(actor, Objects.requireNonNull(create.apply(actor), "behavior"));
      held = current;
    }
    return current.behavior();
  }

  /** バックエンドのシーンは、手書きの欄のメソッドへ。フロントのシーンは、ここでは動かない。goals は、流さない */
  @Override
  public Context<Relay, ResponseDirective> next(Context<Relay, ResponseDirective> to, Actor actor)
      throws Exception {
    return switch (to.scene()) {
      case Relay.Basics.システムは値を確かめる s -> of(actor).basics.システムは値を確かめる(s.value());
      case Relay.Alternatives.システムは値を確かめる s -> of(actor).alternatives.システムは値を確かめる(s.value());
      case Relay.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  /** 入口: 道のコースと、シーンの名前の、両方で引く。無い組（goals、知らないコース、入口の無い名前）は、無いシーン */
  @Override
  public Context<Relay, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" ->
          of(actor).endpoints.basics.システムは値を確かめる(new Endpoints.Basics.入口の値_システムは値を確かめる(raw));
      case "alternatives/システムは値を確かめる" ->
          of(actor)
              .endpoints
              .alternatives
              .システムは値を確かめる(new Endpoints.Alternatives.入口の値_システムは値を確かめる(raw));
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 権限で断られたとき: 入口のあるシーンは、{@code unauthorized} の欄へ。ほかは、行き先なし（{@code null}） */
  @Override
  public Context<Relay, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは値を確かめる" -> of(actor).unauthorized.basics.システムは値を確かめる();
      case "alternatives/システムは値を確かめる" -> of(actor).unauthorized.alternatives.システムは値を確かめる();
      default -> null;
    };
  }

  /** 指示を添えない（次のシーンへ進むか、ゴールで止まる） */
  public static Context<Relay, ResponseDirective> just(Relay scene) {
    return Context.just(scene);
  }

  /** 指示を添える（シナリオは、ここで止まる） */
  public static Context<Relay, ResponseDirective> withDirective(
      Relay scene, ResponseDirective directive) {
    return Context.withDirective(scene, directive);
  }

  /** ゴールに、応答の状態の番号を添える（{@code ResponseDirective.responseWith}） */
  public static Context<Relay, ResponseDirective> withStatus(Relay.Goals goal, long statusCode) {
    return Context.withDirective(goal, new ResponseDirective.responseWith(statusCode));
  }
}
