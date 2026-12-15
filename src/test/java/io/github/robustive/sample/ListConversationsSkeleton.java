package io.github.robustive.sample;

import io.github.robustive.Context;
import io.github.robustive.NotImplementedYet;
import io.github.robustive.RawValues;

/** 試験の見本: ジェネレータが作る骨組みのまま（まだ書いていない） */
public final class ListConversationsSkeleton extends ListConversationsBehaviorBase {

  public ListConversationsSkeleton(SampleActor actor) {
    super(actor);
  }

  @Override
  protected Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(RawValues raw) {
    throw new NotImplementedYet(
        "messaging.listConversations.endpoints.basics.システムは参加している会話の一覧を取得する");
  }

  @Override
  protected Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
      ListConversations.システムは参加している会話の一覧を取得する scene) {
    throw new NotImplementedYet("messaging.listConversations.basics.システムは参加している会話の一覧を取得する");
  }
}
