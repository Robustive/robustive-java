package example.dependencies;

import example.domain.models.AccountId;
import example.domain.models.ConversationSummary;
import example.domain.repositories.ConversationQuery;
import java.util.List;

/** 一覧を引く口の、メモリの中の実装（見本では、偽物。名義によらず、決まった 1 件を返す） */
public final class InMemoryConversationQuery implements ConversationQuery {

  @Override
  public List<ConversationSummary> listParticipating(AccountId accountId) {
    return List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  }
}
