// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.Scenes;
import io.github.robustive.Usecase;
import io.github.robustive.UsecaseFactory;
import java.util.List;

/** messaging.listConversations の入れ物（シーンの型と {@code FACTORY}）。{@code R} のドメインの interface が継ぐ */
public interface ListConversationsUsecase {

  /** usecase: 会話の一覧を見る */
  sealed interface ListConversations extends Scenes {

    /** 名前と、始めてよいかを確かめる関数（定義の static authorizations） */
    UsecaseFactory<ListConversations, ResponseDirective> FACTORY =
        UsecaseFactory.of(
            "messaging", "listConversations", ListConversationsAuthorizer::canAuthorize);

    /** basics のシーン */
    sealed interface Basics extends ListConversations, Scenes.Basic {
      record ユーザは会話の一覧を開く() implements Basics {}

      /** 名義（会員の id）は、入口が、アクターから足す（本文からは取らない） */
      record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}

      static Usecase<ListConversations, ResponseDirective> ユーザは会話の一覧を開く() {
        return FACTORY.create(new ユーザは会話の一覧を開く());
      }

      static Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
          AccountId accountId) {
        return FACTORY.create(new システムは参加している会話の一覧を取得する(accountId));
      }
    }

    /** goals のシーン */
    sealed interface Goals extends ListConversations, Scenes.Goal {
      record システムは会話の一覧を表示する(List<ConversationSummary> conversations) implements Goals {}

      record サインインしていない場合_システムはサインインを求める() implements Goals {}

      record 権限が無い場合_システムはエラー画面を表示する() implements Goals {}

      static Usecase<ListConversations, ResponseDirective> システムは会話の一覧を表示する(
          List<ConversationSummary> conversations) {
        return FACTORY.create(new システムは会話の一覧を表示する(conversations));
      }

      static Usecase<ListConversations, ResponseDirective> サインインしていない場合_システムはサインインを求める() {
        return FACTORY.create(new サインインしていない場合_システムはサインインを求める());
      }

      static Usecase<ListConversations, ResponseDirective> 権限が無い場合_システムはエラー画面を表示する() {
        return FACTORY.create(new 権限が無い場合_システムはエラー画面を表示する());
      }
    }
  }
}
