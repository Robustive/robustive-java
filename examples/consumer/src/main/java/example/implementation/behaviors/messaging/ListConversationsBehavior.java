package example.implementation.behaviors.messaging;

import static example.implementation.behaviors.messaging.ListConversationsDelegate.just;
import static example.implementation.behaviors.messaging.ListConversationsDelegate.withStatus;

import example.domain.actors.ActorKind;
import example.domain.actors.SampleActor;
import example.domain.repositories.ConversationQuery;
import example.domain.usecases.ResponseDirective;
import example.domain.usecases.messaging.ListConversationsUsecase.ListConversations;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Endpoints;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Endpoints.入口の値_システムは参加している会話の一覧を取得する;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Scenes;
import example.implementation.behaviors.messaging.ListConversationsDelegate.Unauthorized;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import java.util.Objects;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞い（手で書く所。骨組みから書き始める）。
 * 口の束とアクターを受けて作る。フィールド（{@code endpoints}、{@code unauthorized}、{@code scenes}）の中に、シーンの処理を書く。
 *
 * <p>注意: フィールドの初期化は、コンストラクタの本体より先に走る。{@code deps} と {@code actor} は、メソッドの中で使う
 * （フィールドの初期化の式の中で、じかに読むと null）。
 *
 * <p>利用側の見本: 入口は、来た値の形のチェックだけ（本文を読まないので、シーンを作るだけ。アクターも {@code deps} も使わない）。名義は、
 * シーンの本体が、アクターから取る。表が断った人は、権限で断られたときの行き先（{@code unauthorized} の {@code
 * システムは参加している会話の一覧を取得する}）が、アクターを見て、だれでもない人（サインインしていない人）にだけ、サインインを求める
 * ゴール（401）を返す。ほか（ゲスト）は {@code null}（行き先なし。権限なしの失敗で終える。規約の決まり 11）。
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
      new Endpoints() {
        @Override
        public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
            入口の値_システムは参加している会話の一覧を取得する raw) {
          // 入口は、来た値の形のチェックだけ（アクターも deps も使わない。名義は、シーンの本体で取る）
          return just(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
        }
      };

  public final Unauthorized unauthorized =
      new Unauthorized() {
        @Override
        public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
          // ゴールを返すのは、だれでもない人が断られたときだけ（規約の決まり 11）
          if (actor.kind() == ActorKind.nobody) {
            return withStatus(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(), 401);
          }
          return null;
        }
      };

  public final Scenes scenes =
      new Scenes() {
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
