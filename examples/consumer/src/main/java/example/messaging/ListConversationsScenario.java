package example.messaging;

import io.github.robustive.Scenario;

/**
 * 利用側の見本（手書きの所）: 振る舞いを、{@link Scenario} を継いだクラスが持つ形。コンストラクタで、振る舞いを委譲として渡す。作り方
 * （{@code (domain, usecase, id) -> new ListConversationsScenario(...)}）を、{@code R} を作るときに渡す。
 */
public final class ListConversationsScenario
    extends Scenario<ListConversations, ResponseDirective> {

  public ListConversationsScenario(
      String domain, String usecase, String id, ListConversationsBehaviorBase behavior) {
    super(domain, usecase, id);
    setDelegate(behavior);
  }
}
