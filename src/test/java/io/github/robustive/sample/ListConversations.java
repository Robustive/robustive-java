// 試験の見本（生成物の形に揃えて、手で書いたもの）
package io.github.robustive.sample;

import io.github.robustive.Scenes;
import java.util.List;

/** usecase: 会話の一覧を見る（messaging.listConversations） */
public sealed interface ListConversations extends Scenes {

  /** basics のシーン */
  sealed interface Basics extends ListConversations, Scenes.Basic {}

  /** goals のシーン */
  sealed interface Goals extends ListConversations, Scenes.Goal {}

  record ユーザは会話の一覧を開く() implements Basics {}

  /** 名義（会員の id）は、入口が、アクターから足す（本文からは取らない） */
  record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}

  record システムは会話の一覧を表示する(List<ConversationSummary> conversations) implements Goals {}

  record サインインしていない場合_システムはサインインを求める() implements Goals {}

  record 権限が無い場合_システムはエラー画面を表示する() implements Goals {}
}
