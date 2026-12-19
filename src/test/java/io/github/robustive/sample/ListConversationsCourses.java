// 試験の見本（生成物の形に揃えて、手で書いたもの）。ユースケースごとの、コースとシーンの選び口
package io.github.robustive.sample;

import io.github.robustive.Robustive;
import io.github.robustive.Usecase;

/** messaging.listConversations のコース。{@code R.messaging.listConversations.basics.シーン(値)} */
public final class ListConversationsCourses {

  private final Robustive.UsecaseFactory<ListConversations, ResponseDirective> usecaseFactory;

  public final Basics basics = new Basics();
  public final Goals goals = new Goals();

  public ListConversationsCourses(
      Robustive.UsecaseFactory<ListConversations, ResponseDirective> usecaseFactory) {
    this.usecaseFactory = usecaseFactory;
  }

  /** basics のシーン */
  public final class Basics {
    private Basics() {}

    public Usecase<ListConversations, ResponseDirective> ユーザは会話の一覧を開く() {
      return usecaseFactory.startingWith(new ListConversations.ユーザは会話の一覧を開く());
    }

    public Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
        AccountId accountId) {
      return usecaseFactory.startingWith(new ListConversations.システムは参加している会話の一覧を取得する(accountId));
    }
  }

  /** goals のシーン */
  public final class Goals {
    private Goals() {}

    public Usecase<ListConversations, ResponseDirective> システムは会話の一覧を表示する(
        java.util.List<ConversationSummary> conversations) {
      return usecaseFactory.startingWith(new ListConversations.システムは会話の一覧を表示する(conversations));
    }

    public Usecase<ListConversations, ResponseDirective> サインインしていない場合_システムはサインインを求める() {
      return usecaseFactory.startingWith(new ListConversations.サインインしていない場合_システムはサインインを求める());
    }

    public Usecase<ListConversations, ResponseDirective> 権限が無い場合_システムはエラー画面を表示する() {
      return usecaseFactory.startingWith(new ListConversations.権限が無い場合_システムはエラー画面を表示する());
    }
  }
}
