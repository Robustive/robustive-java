package io.github.robustive.sample.skeleton;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.NotImplementedYet;
import io.github.robustive.RawValues;
import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.skeleton.ListConversationsDelegate.Basics;
import io.github.robustive.sample.skeleton.ListConversationsDelegate.Endpoints;
import io.github.robustive.sample.skeleton.ListConversationsDelegate.Unauthorized;

/**
 * 試験の見本: ジェネレータが作る骨組みのまま（まだ書いていない）。手で書くクラスは、ユースケースごとに 1 つ（道具の作る {@link
 * ListConversationsDelegate} が、この名前でじかに読む）ので、書いてあるもの（{@code io.github.robustive.sample.ListConversationsBehavior}）と
 * 並べるために、別のパッケージに置く
 */
public final class ListConversationsBehavior {

  /** 口の束（まだ無い） */
  public record Deps() {}

  private final Deps deps;
  private final Actor actor;

  public ListConversationsBehavior(Deps deps, Actor actor) {
    this.deps = deps;
    this.actor = actor;
  }

  public final Endpoints endpoints =
      new Endpoints(
          new Endpoints.Basics() {
            @Override
            public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
                RawValues raw) {
              throw new NotImplementedYet(
                  "messaging.listConversations.endpoints.basics.システムは参加している会話の一覧を取得する");
            }
          });

  public final Unauthorized unauthorized = new Unauthorized(new Unauthorized.Basics() {});

  public final Basics basics =
      new Basics() {
        @Override
        public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
            AccountId accountId) {
          throw new NotImplementedYet("messaging.listConversations.basics.システムは参加している会話の一覧を取得する");
        }
      };
}
