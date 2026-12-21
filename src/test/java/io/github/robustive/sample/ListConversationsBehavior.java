package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.sample.ListConversationsDelegate.Basics;
import io.github.robustive.sample.ListConversationsDelegate.Endpoints;
import io.github.robustive.sample.ListConversationsDelegate.Unauthorized;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import java.util.List;

/**
 * 試験の見本（手書きの所）: 会話の一覧を見る。何も継がない。口の束とアクターを、コンストラクタで受け、欄の中（その場で書くクラス）から、
 * じかに使う。権限が無いときの行き先は、書かない（既定の {@code null}。断られて終える）
 */
public final class ListConversationsBehavior {

  /** 一覧を引く口（試験では、偽物）。検査される例外を投げてよい */
  public interface ConversationQuery {
    List<ConversationSummary> listParticipating(AccountId accountId) throws Exception;
  }

  /** 口の束 */
  public record Deps(ConversationQuery conversationQuery) {}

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
              // 名義の無い人（サインインしていない人）には、始めのシーンを作れないので、サインインを求める。名義は、アクターから足す
              if (!(actor instanceof SampleActor.AccountHolder holder)) {
                return withStatus(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(), 401);
              }
              return Context.just(
                  new ListConversations.Basics.システムは参加している会話の一覧を取得する(holder.accountId()));
            }
          });

  public final Unauthorized unauthorized = new Unauthorized(new Unauthorized.Basics() {});

  public final Basics basics =
      new Basics() {
        @Override
        public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
            AccountId accountId) throws Exception {
          if (!(actor instanceof SampleActor.SignedIn user)
              || !user.accountId().equals(accountId)) {
            throw new IllegalStateException("会話の一覧は、アクター本人の名義でしか引かない");
          }
          return Context.just(
              new ListConversations.Goals.システムは会話の一覧を表示する(
                  deps.conversationQuery().listParticipating(accountId)));
        }
      };

  /** ゴールに、応答の状態の番号を添える */
  private static Context<ListConversations, ResponseDirective> withStatus(
      ListConversations.Goals goal, int statusCode) {
    return Context.withDirective(goal, new ResponseDirective.responseWith(statusCode));
  }
}
