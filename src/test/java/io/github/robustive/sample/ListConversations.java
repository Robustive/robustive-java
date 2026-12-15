// 試験の見本（生成物の形に揃えて、手で書いたもの）。定義: src/domain/usecases/messaging/listConversations.ts
package io.github.robustive.sample;

import io.github.robustive.Scene;
import io.github.robustive.Usecase;
import java.util.List;

/** usecase: 会話の一覧を見る（messaging.listConversations） */
public sealed interface ListConversations extends Scene {

  Usecase USECASE = new Usecase("messaging", "listConversations");

  /** basics のシーン */
  sealed interface Basics extends ListConversations, Scene.Basic {}

  /** goals のシーン */
  sealed interface Goals extends ListConversations, Scene.Goal {}

  record ユーザは会話の一覧を開く() implements Basics {}

  record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}

  record システムは会話の一覧を表示する(List<ConversationSummary> conversations) implements Goals {}

  record サインインしていない場合_システムはサインインを求める() implements Goals {}
}
