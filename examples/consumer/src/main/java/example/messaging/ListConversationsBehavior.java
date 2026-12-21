package example.messaging;

import example.messaging.ListConversationsUsecase.ListConversations;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import java.util.List;

/**
 * 利用側の見本（手書きの所）: 会話の一覧を見る。口の束を、コンストラクタで受けて、コースごとの中身に渡す。アクターは、シーンごとに受ける。
 * 権限が無いときは、エラー画面のゴールで終える（入れ子の {@code Basics} の {@code 権限なし_システムは参加している会話の一覧を取得する}）
 */
public final class ListConversationsBehavior extends ListConversationsBehaviorBase {

  /** 一覧を引く口（見本では、偽物）。検査される例外を投げてよい */
  public interface ConversationQuery {
    List<ConversationSummary> listParticipating(AccountId accountId) throws Exception;
  }

  /** 口の束 */
  public record Deps(ConversationQuery conversationQuery) {}

  public ListConversationsBehavior(Deps deps) {
    super(new Basics(deps));
  }

  /** basics のシーン */
  static final class Basics implements ListConversationsBehaviorBase.Basics {

    private final Deps deps;

    Basics(Deps deps) {
      this.deps = deps;
    }

    @Override
    public Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
        Actor actor, RawValues raw) {
      // 名義の無い人（サインインしていない人）には、始めのシーンを作れないので、サインインを求める。名義は、アクターから足す
      if (!(actor instanceof SampleActor.AccountHolder holder)) {
        return withStatus(new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(), 401);
      }
      return just(new ListConversations.Basics.システムは参加している会話の一覧を取得する(holder.accountId()));
    }

    /** 権限が無いときの行き先（始めのシーンは作れたが、表が許していない）: エラー画面のゴールに、403 を添える */
    @Override
    public Context<ListConversations, ResponseDirective> 権限なし_システムは参加している会話の一覧を取得する(Actor actor) {
      return withStatus(new ListConversations.Goals.権限が無い場合_システムはエラー画面を表示する(), 403);
    }

    @Override
    public Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
        ListConversations.Basics.システムは参加している会話の一覧を取得する scene, Actor actor) throws Exception {
      if (!(actor instanceof SampleActor.SignedIn user)
          || !user.accountId().equals(scene.accountId())) {
        throw new IllegalStateException("会話の一覧は、アクター本人の名義でしか引かない");
      }
      return just(
          new ListConversations.Goals.システムは会話の一覧を表示する(
              deps.conversationQuery().listParticipating(scene.accountId())));
    }
  }
}
