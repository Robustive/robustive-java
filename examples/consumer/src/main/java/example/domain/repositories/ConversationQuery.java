package example.domain.repositories;

import example.domain.models.AccountId;
import example.domain.models.ConversationSummary;
import java.util.List;

/** 一覧を引く口（実装は、Infrastructure 層 {@code example.dependencies} に置く）。検査される例外を投げてよい */
public interface ConversationQuery {
  List<ConversationSummary> listParticipating(AccountId accountId) throws Exception;
}
