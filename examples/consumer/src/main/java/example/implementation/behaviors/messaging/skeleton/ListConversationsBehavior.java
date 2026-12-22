package example.implementation.behaviors.messaging.skeleton;

import example.domain.usecases.ResponseDirective;
import example.domain.usecases.messaging.ListConversationsUsecase.ListConversations;
import example.implementation.behaviors.messaging.skeleton.ListConversationsDelegate.Endpoints;
import example.implementation.behaviors.messaging.skeleton.ListConversationsDelegate.Endpoints.入口の値_システムは参加している会話の一覧を取得する;
import example.implementation.behaviors.messaging.skeleton.ListConversationsDelegate.Scenes;
import example.implementation.behaviors.messaging.skeleton.ListConversationsDelegate.Unauthorized;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.NotImplementedYet;

/**
 * 会話の一覧を見る（messaging.listConversations）の、バックエンドの振る舞い（手で書く所。骨組みから書き始める）。
 * 口の束とアクターを受けて作る。フィールド（{@code endpoints}、{@code unauthorized}、{@code scenes}）の中に、シーンの処理を書く。
 *
 * <p>注意: フィールドの初期化は、コンストラクタの本体より先に走る。{@code deps} と {@code actor} は、メソッドの中で使う
 * （フィールドの初期化の式の中で、じかに読むと null）。
 */
public final class ListConversationsBehavior {

  /** この振る舞いが使う口 */
  public record Deps() {}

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
          // 入口は、来た値の形のチェックだけ（アクターも deps も使わない。規約の決まり 9）
          // 次のシーン:
          //   return just(new ListConversations.Basics.システムは参加している会話の一覧を取得する(…));
          throw new NotImplementedYet(
              "messaging.listConversations.endpoints.basics.システムは参加している会話の一覧を取得する");
        }
      };

  // 権限で断られたときの行き先（書くときは、メソッドを上書きして、ゴールを返す。書かなければ、行き先なし）:
  //   // import example.domain.actors.ActorKind; を足す
  //   @Override
  //   public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
  //     if (actor.kind() == ActorKind.nobody) {
  //       // 行き先のゴール（どれか）:
  //       return just(new ListConversations.Goals.システムは会話の一覧を表示する(…));
  //       return just(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める());
  //     }
  //     return null;
  //   }
  public final Unauthorized unauthorized = new Unauthorized() {};

  public final Scenes scenes =
      new Scenes() {
        @Override
        public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
          // 次のシーン（条件を書いて、どれかへ進む）:
          //   return just(new ListConversations.Goals.システムは会話の一覧を表示する(…));
          //   return just(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める());
          throw new NotImplementedYet("messaging.listConversations.basics.システムは参加している会話の一覧を取得する");
        }
      };
}
