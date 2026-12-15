// 試験の見本（生成物の形に揃えて、手で書いたもの）。定義: src/domain/usecases/messaging/listConversations.ts
package io.github.robustive.sample;

import io.github.robustive.Choreography;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.SceneNotFound;
import io.github.robustive.ShouldNotRunHere;
import io.github.robustive.Usecase;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞いの枠。手書きのクラスが継いで、abstract のメソッドを書く。
 */
public abstract class ListConversationsBehaviorBase
    implements Choreography<ListConversations, ResponseDirective> {

  protected final SampleActor actor;

  protected ListConversationsBehaviorBase(SampleActor actor) {
    this.actor = actor;
  }

  /** 入口: basics.システムは参加している会話の一覧を取得する。本文は、まだ確かめていない生の値 */
  protected abstract Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
      RawValues raw) throws Exception;

  /** basics: システムは参加している会話の一覧を取得する */
  protected abstract Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
      ListConversations.システムは参加している会話の一覧を取得する scene) throws Exception;

  @Override
  public final Usecase usecase() {
    return ListConversations.USECASE;
  }

  @Override
  public final Context<ListConversations, ResponseDirective> next(ListConversations scene)
      throws Exception {
    return switch (scene) {
      case ListConversations.ユーザは会話の一覧を開く s -> throw new ShouldNotRunHere(usecase().pathOf(s));
      case ListConversations.システムは参加している会話の一覧を取得する s -> システムは参加している会話の一覧を取得する(s);
      case ListConversations.Goals g ->
          throw new IllegalStateException("goals は流さない: " + usecase().pathOf(g));
    };
  }

  @Override
  public final Context<ListConversations, ResponseDirective> entry(
      String course, String sceneName, RawValues raw) throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> 入口_システムは参加している会話の一覧を取得する(raw);
      default -> throw new SceneNotFound(usecase().entryPathOf(course, sceneName));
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
