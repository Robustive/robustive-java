// 試験の見本（生成物の形に揃えて、手で書いたもの）
package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.Scenario;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.ShouldNotRunHere;
import io.github.robustive.Usecase;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞いの枠。手書きのクラスが継いで、abstract のメソッドを書く。
 * アクターは、{@link #next} と {@link #entry} の引数で受けて、シーンごとのメソッドに渡す。
 */
public abstract class ListConversationsBehaviorBase
    implements ScenarioDelegate<ListConversations, ResponseDirective> {

  /** 入口: basics.システムは参加している会話の一覧を取得する。本文は、まだ確かめていない生の値 */
  protected abstract Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
      RawValues raw, Actor actor) throws Exception;

  /** basics: システムは参加している会話の一覧を取得する */
  protected abstract Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
      ListConversations.システムは参加している会話の一覧を取得する scene, Actor actor) throws Exception;

  @Override
  public boolean authorize(Actor actor, String domain, String usecase) {
    return actor.isAuthorizedTo(domain, usecase);
  }

  @Override
  public final Context<ListConversations, ResponseDirective> next(
      Context<ListConversations, ResponseDirective> to,
      Actor actor,
      Scenario<ListConversations, ResponseDirective> scenario)
      throws Exception {
    return switch (to.scene()) {
      case ListConversations.ユーザは会話の一覧を開く s ->
          throw new ShouldNotRunHere(Usecase.pathOf(scenario.domain(), scenario.usecase(), s));
      case ListConversations.システムは参加している会話の一覧を取得する s -> システムは参加している会話の一覧を取得する(s, actor);
      case ListConversations.Goals g ->
          throw new IllegalStateException(
              "goals は流さない: " + Usecase.pathOf(scenario.domain(), scenario.usecase(), g));
    };
  }

  @Override
  public final Context<ListConversations, ResponseDirective> entry(
      String course,
      String sceneName,
      RawValues raw,
      Actor actor,
      Scenario<ListConversations, ResponseDirective> scenario)
      throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> 入口_システムは参加している会話の一覧を取得する(raw, actor);
      default ->
          throw new SceneNotFound(
              Usecase.entryPathOf(scenario.domain(), scenario.usecase(), course, sceneName));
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
