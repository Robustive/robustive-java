package example.messaging;

import example.messaging.ListConversationsDelegate.Basics;
import example.messaging.ListConversationsDelegate.Endpoints;
import example.messaging.ListConversationsDelegate.Unauthorized;
import example.messaging.ListConversationsUsecase.ListConversations;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import java.util.List;

/**
 * 利用側の見本（手書きの所）: 会話の一覧を見る。何も継がない。口の束とアクターを、コンストラクタで受け、欄の中（その場で書くクラス）から、
 * じかに使う。権限が無いときは、エラー画面のゴールで終える（{@code unauthorized.basics} の {@code システムは参加している会話の一覧を取得する}）
 */
public final class ListConversationsBehavior {

  /** 一覧を引く口（見本では、偽物）。検査される例外を投げてよい */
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

  public final Unauthorized unauthorized =
      new Unauthorized(
          new Unauthorized.Basics() {
            /** 権限が無いときの行き先（始めのシーンは作れたが、表が許していない）: エラー画面のゴールに、403 を添える */
            @Override
            public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
              return withStatus(new ListConversations.Goals.権限が無い場合_システムはエラー画面を表示する(), 403);
            }
          });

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
