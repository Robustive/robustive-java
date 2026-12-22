package example.implementation.behaviors.messaging;

import static example.implementation.behaviors.messaging.ListConversationsDelegate.just;
import static example.implementation.behaviors.messaging.ListConversationsDelegate.withStatus;

import example.domain.actors.SampleActor;
import example.domain.repositories.ConversationQuery;
import example.domain.usecases.ResponseDirective;
import example.domain.usecases.messaging.ListConversationsUsecase.ListConversations;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Basics;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Endpoints;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Endpoints.Basics.入口の値_システムは参加している会話の一覧を取得する;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Unauthorized;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import java.util.Objects;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞い（手で書く所。骨組みから書き始める）。
 * 口の束とアクターを受けて作る。欄（{@code endpoints}、{@code unauthorized}、{@code basics}、{@code alternatives}）の中に、
 * シーンの処理を書く。
 *
 * <p>注意: 欄の初期化は、コンストラクタの本体より先に走る。{@code deps} と {@code actor} は、メソッドの中で使う
 * （欄の初期化の式の中で、じかに読むと null）。
 *
 * <p>利用側の見本: 入口は、来た値の形のチェックだけ（本文を読まないので、シーンを作るだけ。アクターも {@code deps} も使わない）。名義は、
 * シーンの本体が、アクターから取る。表が断った人は、権限で断られたときの行き先（{@code unauthorized.basics} の {@code
 * システムは参加している会話の一覧を取得する}）が、アクターを見て、サインインしていなければサインインを求めるゴール（401）、ほか（ゲスト）は
 * エラー画面のゴール（403）で終える。
 */
public final class ListConversationsBehavior {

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
              // 入口は、来た値の形のチェックだけ（アクターも deps も使わない。名義は、シーンの本体で取る）
              return just(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
            }
          });

  public final Unauthorized unauthorized =
      new Unauthorized(
          new Unauthorized.Basics() {
            /**
             * 権限で断られたときの行き先（表が許していない）: サインインしていない人には、サインインを求めるゴールに 401 を、ほか（ゲスト）には、
             * エラー画面のゴールに 403 を添える
             */
            @Override
            public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
              if (actor instanceof SampleActor.Nobody) {
                return withStatus(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(), 401);
              }
              return withStatus(new ListConversations.Goals.権限が無い場合_システムはエラー画面を表示する(), 403);
            }
          });

  public final Basics basics =
      new Basics() {
        @Override
        public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する()
            throws Exception {
          // 名義は、アクターから取る（表が許した人だけが、ここに来る）
          if (!(actor instanceof SampleActor.AccountHolder holder)) {
            throw new IllegalStateException("名義の無いアクターでは、会話の一覧を引かない");
          }
          return just(
              new ListConversations.Goals.システムは会話の一覧を表示する(
                  deps.conversationQuery().listParticipating(holder.accountId())));
        }
      };
}
