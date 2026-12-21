// 試験の見本（生成物の形に揃えて、手で書いたもの）
package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.ShouldNotRunHere;
import io.github.robustive.Usecase;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import java.util.Objects;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞いの枠。手で書くメソッドは、コースごとの入れ子の interface（{@link
 * Basics}）に入れる（シーンの無いコースの interface は、作らない）。手書きのクラスが、この枠を継ぎ、入れ子の interface を実装したものを、
 * コンストラクタで渡す。アクターは、{@link #next} と {@link #validateEntry} と {@link #unauthorized} の引数で受けて、入れ子のメソッドに渡す。
 * ドメインとユースケースの名前は、{@code FACTORY} から取る
 */
public abstract class ListConversationsBehaviorBase
    implements ScenarioDelegate<ListConversations, ResponseDirective> {

  private static final String DOMAIN = ListConversations.FACTORY.domain();
  private static final String USECASE = ListConversations.FACTORY.usecase();

  /** basics のシーンの、手で書くメソッド */
  public interface Basics {

    /** basics: システムは参加している会話の一覧を取得する */
    Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
        ListConversations.Basics.システムは参加している会話の一覧を取得する scene, Actor actor) throws Exception;

    /** 入口: basics.システムは参加している会話の一覧を取得する。本文は、まだ確かめていない生の値 */
    Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
        Actor actor, RawValues raw) throws Exception;

    /** 権限が無かったときの行き先: basics.システムは参加している会話の一覧を取得する。既定は {@code null}（行き先なし） */
    default Context<ListConversations, ResponseDirective> 権限なし_システムは参加している会話の一覧を取得する(Actor actor)
        throws Exception {
      return null;
    }
  }

  /** basics のシーンの振る舞い */
  public final Basics basics;

  protected ListConversationsBehaviorBase(Basics basics) {
    this.basics = Objects.requireNonNull(basics, "basics");
  }

  @Override
  public final Context<ListConversations, ResponseDirective> next(
      Context<ListConversations, ResponseDirective> to, Actor actor) throws Exception {
    return switch (to.scene()) {
      case ListConversations.Basics.ユーザは会話の一覧を開く s ->
          throw new ShouldNotRunHere(Usecase.pathOf(DOMAIN, USECASE, s));
      case ListConversations.Basics.システムは参加している会話の一覧を取得する s ->
          basics.システムは参加している会話の一覧を取得する(s, actor);
      case ListConversations.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  @Override
  public final Context<ListConversations, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> basics.入口_システムは参加している会話の一覧を取得する(actor, raw);
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 入口のあるシーンは、入れ子の {@code 権限なし_<シーン>} へ振り分ける。ほかは、行き先なし（{@code null}） */
  @Override
  public final Context<ListConversations, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> basics.権限なし_システムは参加している会話の一覧を取得する(actor);
      default -> null;
    };
  }

  protected static Context<ListConversations, ResponseDirective> just(ListConversations scene) {
    return Context.just(scene);
  }

  /** ゴールに、応答の状態の番号を添える */
  protected static Context<ListConversations, ResponseDirective> withStatus(
      ListConversations.Goals goal, int statusCode) {
    return Context.withDirective(goal, new ResponseDirective.responseWith(statusCode));
  }
}
