package example.messaging;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.Scenario;
import java.util.List;

/**
 * 利用側の見本（手書きの所）: 会話の一覧を見る。口の束を、コンストラクタで受ける。アクターは、シーンごとに受ける。権限が無いときは、エラー画面の
 * ゴールで終える（{@link #unauthorized}）
 */
public final class ListConversationsBehavior extends ListConversationsBehaviorBase {

  /** 一覧を引く口（見本では、偽物）。検査される例外を投げてよい */
  public interface ConversationQuery {
    List<ConversationSummary> listParticipating(AccountId accountId) throws Exception;
  }

  /** 口の束 */
  public record Deps(ConversationQuery conversationQuery) {}

  private final Deps deps;

  public ListConversationsBehavior(Deps deps) {
    this.deps = deps;
  }

  @Override
  protected Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
      RawValues raw, Actor actor) {
    // 名義の無い人（サインインしていない人）には、始めのシーンを作れないので、サインインを求める。名義は、アクターから足す
    if (!(actor instanceof SampleActor.AccountHolder holder)) {
      return withStatus(new ListConversations.サインインしていない場合_システムはサインインを求める(), 401);
    }
    return just(new ListConversations.システムは参加している会話の一覧を取得する(holder.accountId()));
  }

  /** 権限が無いときの行き先（始めのシーンは作れたが、表が許していない）: エラー画面のゴールに、403 を添える */
  @Override
  public Context<ListConversations, ResponseDirective> unauthorized(
      Actor actor,
      String course,
      String sceneName,
      Scenario<ListConversations, ResponseDirective> scenario) {
    return withStatus(new ListConversations.権限が無い場合_システムはエラー画面を表示する(), 403);
  }

  @Override
  protected Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
      ListConversations.システムは参加している会話の一覧を取得する scene, Actor actor) throws Exception {
    if (!(actor instanceof SampleActor.SignedIn user)
        || !user.accountId().equals(scene.accountId())) {
      throw new IllegalStateException("会話の一覧は、アクター本人の名義でしか引かない");
    }
    return just(
        new ListConversations.システムは会話の一覧を表示する(
            deps.conversationQuery().listParticipating(scene.accountId())));
  }
}
