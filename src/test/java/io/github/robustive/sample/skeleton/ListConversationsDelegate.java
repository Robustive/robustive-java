// 試験の見本（生成物の形に揃えて、手で書いたもの）。骨組みのままのユースケースの置き場。中身は、io.github.robustive.sample.ListConversationsDelegate と同じ（道具が作るもの）
package io.github.robustive.sample.skeleton;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.ShouldNotRunHere;
import io.github.robustive.Usecase;
import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.ResponseDirective;
import java.util.Objects;
import java.util.function.Function;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの委譲。道具が毎回作る（手で直さない）。手で書くクラス（{@link
 * ListConversationsBehavior}）の欄（{@code endpoints}、{@code unauthorized}、{@code basics}）を、名前でじかに読んで、シーンと入口と権限の
 * 行き先を振り分ける。シーンの無いまとまり（alternatives）は、作らない。手で書くクラスは、アクターが同じ（同じインスタンス）あいだ、1 つを使い回す
 */
public final class ListConversationsDelegate
    implements ScenarioDelegate<ListConversations, ResponseDirective> {

  private static final String DOMAIN = ListConversations.FACTORY.domain();
  private static final String USECASE = ListConversations.FACTORY.usecase();

  /** basics のシーンの、手で書くメソッド。引数は、シーンの項目 */
  public interface Basics {

    /** basics: システムは参加している会話の一覧を取得する */
    Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(AccountId accountId)
        throws Exception;
  }

  /** 入口（外から来た、まだ確かめていない生の値から、始めのシーンを作る）。コースごと */
  public static final class Endpoints {

    /** basics の入口 */
    public interface Basics {

      /** 入口: basics.システムは参加している会話の一覧を取得する */
      Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(RawValues raw)
          throws Exception;
    }

    /** basics の入口 */
    public final Basics basics;

    public Endpoints(Basics basics) {
      this.basics = Objects.requireNonNull(basics, "basics");
    }
  }

  /** 権限が無かったときの行き先（入口のあるシーンだけ）。コースごと。書かなければ {@code null}（行き先なし） */
  public static final class Unauthorized {

    /** basics の、権限が無かったときの行き先 */
    public interface Basics {

      /** 権限が無かったときの行き先: basics.システムは参加している会話の一覧を取得する。既定は {@code null}（行き先なし） */
      default Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する()
          throws Exception {
        return null;
      }
    }

    /** basics の、権限が無かったときの行き先 */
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
    var h = held;
    if (h != null && h.actor() == actor) {
      return h.behavior();
    }
    var behavior = Objects.requireNonNull(create.apply(actor), "create が null を返した");
    held = new Held(actor, behavior);
    return behavior;
  }

  @Override
  public Context<ListConversations, ResponseDirective> next(
      Context<ListConversations, ResponseDirective> to, Actor actor) throws Exception {
    var b = of(actor);
    return switch (to.scene()) {
      case ListConversations.Basics.ユーザは会話の一覧を開く s ->
          throw new ShouldNotRunHere(Usecase.pathOf(DOMAIN, USECASE, s));
      case ListConversations.Basics.システムは参加している会話の一覧を取得する(var accountId) ->
          b.basics.システムは参加している会話の一覧を取得する(accountId);
      case ListConversations.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  @Override
  public Context<ListConversations, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    var b = of(actor);
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> b.endpoints.basics.システムは参加している会話の一覧を取得する(raw);
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 入口のあるシーンは、{@code unauthorized} の欄へ振り分ける。ほかは、行き先なし（{@code null}） */
  @Override
  public Context<ListConversations, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) throws Exception {
    var b = of(actor);
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> b.unauthorized.basics.システムは参加している会話の一覧を取得する();
      default -> null;
    };
  }
}
