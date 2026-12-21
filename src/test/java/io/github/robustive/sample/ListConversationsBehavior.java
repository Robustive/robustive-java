package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import java.util.List;

/**
 * 試験の見本（手書きの所）: 会話の一覧を見る。口の束を、コンストラクタで受けて、コースごとの中身に渡す。アクターは、シーンごとに受ける。
 * 権限が無いときの行き先は、書かない（既定の {@code null}。断られて終える）
 */
public final class ListConversationsBehavior extends ListConversationsBehaviorBase {

  /** 一覧を引く口（試験では、偽物）。検査される例外を投げてよい */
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
