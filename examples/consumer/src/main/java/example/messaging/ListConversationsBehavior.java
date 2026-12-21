package example.messaging;

import static example.messaging.ListConversationsDelegate.just;
import static example.messaging.ListConversationsDelegate.withStatus;

import example.messaging.ListConversationsDelegate.Basics;
import example.messaging.ListConversationsDelegate.Endpoints;
import example.messaging.ListConversationsDelegate.Endpoints.Basics.入口の値_システムは参加している会話の一覧を取得する;
import example.messaging.ListConversationsDelegate.Unauthorized;
import example.messaging.ListConversationsUsecase.ListConversations;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import java.util.List;
import java.util.Objects;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞い（手で書く所。骨組みから書き始める）。
 * 口の束とアクターを受けて作る。欄（{@code endpoints}、{@code unauthorized}、{@code basics}、{@code alternatives}）の中に、
 * シーンの処理を書く。
 *
 * <p>注意: 欄の初期化は、コンストラクタの本体より先に走る。{@code deps} と {@code actor} は、メソッドの中で使う
 * （欄の初期化の式の中で、じかに読むと null）。
 *
 * <p>利用側の見本: 名義は、入口が、アクターから足す。名義の無い人には、サインインを求める（401）。始めのシーンは作れたが、表が許して
 * いない人は、エラー画面のゴールで終える（403。{@code unauthorized.basics} の {@code システムは参加している会話の一覧を取得する}）。
 */
public final class ListConversationsBehavior {

  /** 一覧を引く口（見本では、偽物）。検査される例外を投げてよい */
  public interface ConversationQuery {
    List<ConversationSummary> listParticipating(AccountId accountId) throws Exception;
  }

  /** この振る舞いが使う口 */
  public record Deps(ConversationQuery conversationQuery) {
    public Deps {
      Objects.requireNonNull(conversationQuery, "conversationQuery");
    }
  }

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
                入口の値_システムは参加している会話の一覧を取得する raw) {
              // 名義の無い人（サインインしていない人）には、始めのシーンを作れないので、サインインを求める。名義は、アクターから足す
              if (!(actor instanceof SampleActor.AccountHolder holder)) {
                return withStatus(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(), 401);
              }
              return just(new ListConversations.Basics.システムは参加している会話の一覧を取得する(holder.accountId()));
            }
          });

  public final Unauthorized unauthorized =
      new Unauthorized(
          new Unauthorized.Basics() {
            /** 権限で断られたときの行き先（始めのシーンは作れたが、表が許していない）: エラー画面のゴールに、403 を添える */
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
          return just(
              new ListConversations.Goals.システムは会話の一覧を表示する(
                  deps.conversationQuery().listParticipating(accountId)));
        }
      };
}
