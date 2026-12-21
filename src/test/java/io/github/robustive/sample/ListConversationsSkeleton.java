package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.NotImplementedYet;
import io.github.robustive.RawValues;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;

/** 試験の見本: ジェネレータが作る骨組みのまま（まだ書いていない） */
public final class ListConversationsSkeleton extends ListConversationsBehaviorBase {

  public ListConversationsSkeleton() {
    super(new Basics());
  }

  /** basics のシーン */
  static final class Basics implements ListConversationsBehaviorBase.Basics {

    @Override
    public Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
        Actor actor, RawValues raw) {
      throw new NotImplementedYet(
          "messaging.listConversations.endpoints.basics.システムは参加している会話の一覧を取得する");
    }

    @Override
    public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
        ListConversations.Basics.システムは参加している会話の一覧を取得する scene, Actor actor) {
      throw new NotImplementedYet("messaging.listConversations.basics.システムは参加している会話の一覧を取得する");
    }
  }
}
