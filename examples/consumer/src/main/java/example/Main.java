package example;

import example.messaging.AccountId;
import example.messaging.ConversationSummary;
import example.messaging.ListConversations;
import example.messaging.ListConversationsBehavior;
import example.messaging.ListConversationsSkeleton;
import example.messaging.ResponseDirective;
import example.messaging.SampleActor;
import io.github.robustive.Choreography;
import io.github.robustive.Completion;
import io.github.robustive.Context;
import io.github.robustive.FailureReason;
import io.github.robustive.RawValues;
import io.github.robustive.Result;
import io.github.robustive.Scenario;
import io.github.robustive.Start;
import java.util.List;

/**
 * 利用側の見本の入口。書いてある振る舞いで、シナリオを 1 本流し、続けて、骨組みのままで流す。出すのは、返ってきた結果から読んだものだけ。
 */
public final class Main {

  /** 入口のコース */
  static final String COURSE = "basics";

  /** 入口のシーン */
  static final String ENTRY = "システムは参加している会話の一覧を取得する";

  private Main() {}

  public static void main(String[] args) {
    var actor = new SampleActor.SignedIn(new AccountId("account-1"));
    // 一覧を引く口は、偽物（決まった 1 件を返す）
    ListConversationsBehavior.ConversationQuery query =
        accountId -> List.of(new ConversationSummary("conversation-1", "はじめての会話"));

    System.out.println(
        "[書いてある振る舞い] " + ListConversations.USECASE + " を、入口 " + COURSE + "/" + ENTRY + " から流す");
    print(
        run(
            actor,
            new ListConversationsBehavior(actor, new ListConversationsBehavior.Deps(query))));

    System.out.println("[骨組みのまま] 同じ入口から流す");
    print(run(actor, new ListConversationsSkeleton(actor)));
  }

  /** 入口から 1 回流す */
  static Result<ListConversations, ResponseDirective> run(
      SampleActor actor, Choreography<ListConversations, ResponseDirective> choreography) {
    return new Scenario()
        .run(
            "example-run",
            actor,
            choreography,
            Start.fromEntry(COURSE, ENTRY, RawValues.empty()),
            Completion.NONE);
  }

  private static void print(Result<ListConversations, ResponseDirective> result) {
    var performed = result.performed();
    if (performed.isEmpty()) {
      System.out.println("  通ったシーン: なし");
    }
    for (int i = 0; i < performed.size(); i++) {
      System.out.println("  通ったシーン " + (i + 1) + ": " + describe(performed.get(i)));
    }
    switch (result) {
      case Result.Success<ListConversations, ResponseDirective> success ->
          System.out.println("  結果: 成功。着いた所 = " + describe(success.last()));
      case Result.Failure<ListConversations, ResponseDirective> failure -> {
        System.out.println("  結果: 失敗。種類 = " + kindOf(failure.reason()));
        if (failure.reason() instanceof FailureReason.NotImplementedYet(var error)) {
          System.out.println("  getMessage() = " + error.getMessage());
        }
      }
    }
  }

  private static String describe(Context<ListConversations, ResponseDirective> context) {
    String text = context.course() + "." + context.sceneName();
    if (context.scene() instanceof ListConversations.システムは会話の一覧を表示する(var conversations)) {
      text += "（会話 " + conversations.size() + " 件）";
    }
    return context.hasDirective() ? text + "（指示: " + context.directive() + "）" : text;
  }

  private static String kindOf(FailureReason reason) {
    return "FailureReason." + reason.getClass().getSimpleName();
  }
}
