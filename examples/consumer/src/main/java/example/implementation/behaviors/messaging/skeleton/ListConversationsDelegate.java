// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない）。example.implementation.behaviors.messaging.ListConversationsDelegate の写し
// （パッケージだけが違う）。骨組みのままの手書きのクラスを、書いてあるものと並べるために、別のパッケージに置く（手本の都合）
package example.implementation.behaviors.messaging.skeleton;

import example.domain.usecases.ResponseDirective;
import example.domain.usecases.messaging.ListConversationsUsecase.ListConversations;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.ShouldNotRunHere;
import io.github.robustive.Usecase;
import java.util.Objects;
import java.util.function.Function;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞いをつなぐ（実行の仕組みの {@code ScenarioDelegate}）。
 * 手で書く {@code ListConversationsBehavior} の欄を、名前でじかに読んで、シーンと入口と権限の行き先を振り分ける。
 * 手で書くクラスは、アクターが同じ（同じインスタンス）あいだ、1 つを使い回す。
 * 入口は、入口の型（{@code ListConversationsEndpoints}）にあるシーン。
 */
public final class ListConversationsDelegate
    implements ScenarioDelegate<ListConversations, ResponseDirective> {
  private static final String DOMAIN = ListConversations.FACTORY.domain();
  private static final String USECASE = ListConversations.FACTORY.usecase();

  /** basics の、バックエンドのシーン（引数は、シーンの項目） */
  public interface Basics {
    /** basics: システムは参加している会話の一覧を取得する */
    Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() throws Exception;
  }

  /**
   * 入口（外から来た、まだ確かめていない値から、始めのシーンを作る）。コースごと。
   * 入口は、来た値の形のチェックだけ（アクターも口の束も使わない。規約の決まり 9）。
   */
  public static final class Endpoints {

    /** basics の入口 */
    public interface Basics {
      /** 入口: basics.システムは参加している会話の一覧を取得する。本文は、まだ確かめていない値（読み手で、項目ごとに読む） */
      Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
          入口の値_システムは参加している会話の一覧を取得する raw) throws Exception;

      /**
       * 入口 basics.システムは参加している会話の一覧を取得する の値の読み手（入口の型 {@code ListConversationsEndpoints} の項目ごとのメソッド）。
       * どれも、まだ確かめていない値を返す: 文字、数、真偽の項目は、型が合わなければ空。そのほかの型の項目は、生の値のまま。
       * 形の確かめは、手書きの入口が行う。
       */
      final class 入口の値_システムは参加している会話の一覧を取得する {

        private final RawValues raw;

        /** 同じパッケージ（振る舞いをつなぐクラスと、試験）から作る */
        入口の値_システムは参加している会話の一覧を取得する(RawValues raw) {
          this.raw = Objects.requireNonNull(raw, "raw");
        }
      }
    }

    public final Basics basics;

    public Endpoints(Basics basics) {
      this.basics = Objects.requireNonNull(basics, "basics");
    }
  }

  /** 権限で断られたときの行き先（入口のあるシーンだけ）。コースごと。書かなければ {@code null}（行き先なし） */
  public static final class Unauthorized {

    /** basics の、権限で断られたときの行き先 */
    public interface Basics {
      /** 行き先: basics.システムは参加している会話の一覧を取得する。既定は {@code null}（行き先なし） */
      default Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する()
          throws Exception {
        return null;
      }
    }

    public final Basics basics;

    public Unauthorized(Basics basics) {
      this.basics = Objects.requireNonNull(basics, "basics");
    }
  }

  /** 手で書くクラスと、それを作ったアクター（1 つの欄で持ち、組を取り違えない） */
  private record Held(Actor actor, ListConversationsBehavior behavior) {}

  private final Function<Actor, ListConversationsBehavior> create;

  private volatile Held held;

  /**
   * @param create アクターから、手で書くクラスを作る（{@code actor -> new ListConversationsBehavior(deps, actor)}）
   */
  public ListConversationsDelegate(Function<Actor, ListConversationsBehavior> create) {
    this.create = Objects.requireNonNull(create, "create");
  }

  /** 来たアクターの、手で書くクラス。持っているものを作ったアクターと、同じインスタンスでなければ、作り直す */
  private ListConversationsBehavior of(Actor actor) {
    Held current = held;
    if (current == null || current.actor() != actor) {
      current = new Held(actor, Objects.requireNonNull(create.apply(actor), "behavior"));
      held = current;
    }
    return current.behavior();
  }

  /** バックエンドのシーンは、手書きの欄のメソッドへ。フロントのシーンは、ここでは動かない。goals は、流さない */
  @Override
  public Context<ListConversations, ResponseDirective> next(
      Context<ListConversations, ResponseDirective> to, Actor actor) throws Exception {
    return switch (to.scene()) {
      case ListConversations.Basics.ユーザは会話の一覧を開く s ->
          throw new ShouldNotRunHere(Usecase.pathOf(DOMAIN, USECASE, s));
      case ListConversations.Basics.システムは参加している会話の一覧を取得する s ->
          of(actor).basics.システムは参加している会話の一覧を取得する();
      case ListConversations.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  /** 入口: 道のコースと、シーンの名前の、両方で引く。無い組（goals、知らないコース、入口の無い名前）は、無いシーン */
  @Override
  public Context<ListConversations, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" ->
          of(actor)
              .endpoints
              .basics
              .システムは参加している会話の一覧を取得する(new Endpoints.Basics.入口の値_システムは参加している会話の一覧を取得する(raw));
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 権限で断られたとき: 入口のあるシーンは、{@code unauthorized} の欄へ。ほかは、行き先なし（{@code null}） */
  @Override
  public Context<ListConversations, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> of(actor).unauthorized.basics.システムは参加している会話の一覧を取得する();
      default -> null;
    };
  }

  /** 指示を添えない（次のシーンへ進むか、ゴールで止まる） */
  public static Context<ListConversations, ResponseDirective> just(ListConversations scene) {
    return Context.just(scene);
  }

  /** 指示を添える（シナリオは、ここで止まる） */
  public static Context<ListConversations, ResponseDirective> withDirective(
      ListConversations scene, ResponseDirective directive) {
    return Context.withDirective(scene, directive);
  }

  /** ゴールに、応答の状態の番号を添える（{@code ResponseDirective.responseWith}） */
  public static Context<ListConversations, ResponseDirective> withStatus(
      ListConversations.Goals goal, long statusCode) {
    return Context.withDirective(goal, new ResponseDirective.responseWith(statusCode));
  }
}
