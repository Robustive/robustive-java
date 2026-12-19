package example;

import example.messaging.AccountId;
import example.messaging.ConversationSummary;
import example.messaging.ListConversations;
import example.messaging.ListConversationsBehavior;
import example.messaging.ListConversationsBehaviorBase;
import example.messaging.ListConversationsScenario;
import example.messaging.ListConversationsSkeleton;
import example.messaging.ResponseDirective;
import example.messaging.SampleActor;
import io.github.robustive.Context;
import io.github.robustive.FailureReason;
import io.github.robustive.InteractResult;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.Usecase;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 利用側の見本の入口。書いてある振る舞いで、シナリオを流し、続けて、骨組みのままで流し、最後に、権限の無いアクターで流す（サインインしていない人は、入口のゴールで終える。表が許していない種別の人は、権限が無いときの行き先
 * （{@code unauthorized}）で終える）。振る舞いの持たせ方は 3 通り（{@code set}
 * で渡す形と、{@code Scenario} を継いだクラスが持つ形と、名前と生の値から作るときに、{@code R} の型の付いた {@code usecaseFrom} に
 * {@code R.Delegates} で渡す形）。{@code R.Delegates} の {@code Supplier} を {@link CompletionRecorder} で包んで、後始末を付ける形も、1 つ置く。出すのは、返ってきた結果から読んだものだけ（毎回変わる id と時刻は出さない）。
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
    var written = new ListConversationsBehavior(new ListConversationsBehavior.Deps(query));
    var skeleton = new ListConversationsSkeleton();

    System.out.println("[書いてある振る舞い] messaging.listConversations");
    System.out.println("(1) シーン " + COURSE + "." + ENTRY + " から流す。振る舞いは set で渡す");
    print(fromScene(new R(), actor, written));
    System.out.println("(2) (1) と同じシーンから流す。振る舞いは Scenario を継いだクラスが持つ（set しない）");
    print(fromSceneHeld(holding(written), actor));
    System.out.println("(3) (1) と同じシーンから、仮想スレッドで流す（interactedByAsync）。結果を待つ");
    print(fromSceneAsync(new R(), actor, written));
    System.out.println(
        "(4) 名前と生の値から、入口 "
            + COURSE
            + "/"
            + ENTRY
            + " から流す。振る舞いは Delegates で、その場で渡す（R の型の付いた usecaseFrom）");
    print(
        fromEntryWith(
            new R(),
            actor,
            () -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(query))));
    System.out.println(
        "(5) (4) と同じ。Delegates の Supplier を CompletionRecorder で包み、完了したときに 1 行出す（ユースケースごとに包む後始末）");
    print(
        fromEntryWithCompletion(
            new R(),
            actor,
            () -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(query)),
            Main::printCompletion));

    System.out.println("[骨組みのまま] messaging.listConversations");
    System.out.println("(1) 同じシーンから流す。振る舞いは set で渡す");
    print(fromScene(new R(), actor, skeleton));
    System.out.println("(2) 同じ入口から流す。振る舞いは Delegates で、その場で渡す");
    print(fromEntryWith(new R(), actor, ListConversationsSkeleton::new));

    System.out.println("[権限が無い] messaging.listConversations");
    System.out.println(
        "(1) サインインしていない人が、入口 "
            + COURSE
            + "/"
            + ENTRY
            + " から流す。名義が無いので、入口がサインインを求めるゴールを返し、表を通らずに終える（権限で断った印は付かない）");
    print(
        fromEntryWith(
            new R(),
            new SampleActor.Nobody(),
            () -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(query))));
    System.out.println(
        "(2) 表が許していない種別の人（ゲスト。名義は持つ）が、同じ入口から流す。入口は始めのシーンを作るが、表が断り、振る舞いの unauthorized が返したエラー画面のゴール（403）で終える");
    print(
        fromEntryWith(
            new R(),
            new SampleActor.Guest(new AccountId("account-2")),
            () -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(query))));
  }

  /** 振る舞いを、Scenario を継いだクラスが持つ形の R */
  static R holding(ListConversationsBehaviorBase behavior) {
    return new R(
        R.Requirements.plain()
            .withMessaging(messaging ->
                messaging.withListConversations((domain, usecase, id) ->
                    new ListConversationsScenario(domain, usecase, id, behavior))));
  }

  /** シーンから流す。振る舞いは set で渡す */
  static InteractResult<ListConversations, ResponseDirective> fromScene(
      R R, SampleActor.SignedIn actor, ListConversationsBehaviorBase behavior) {
    return R.messaging
        .listConversations
        .basics
        .システムは参加している会話の一覧を取得する(actor.accountId())
        .set(behavior)
        .interactedBy(actor);
  }

  /** シーンから、仮想スレッドで流し、結果を待つ */
  static InteractResult<ListConversations, ResponseDirective> fromSceneAsync(
      R R, SampleActor.SignedIn actor, ListConversationsBehaviorBase behavior) {
    return R.messaging
        .listConversations
        .basics
        .システムは参加している会話の一覧を取得する(actor.accountId())
        .set(behavior)
        .interactedByAsync(actor)
        .join();
  }

  /** シーンから流す。振る舞いは、R を作るときに渡してある（{@code Scenario} を継いだクラスが持つ。{@code set} しない） */
  static InteractResult<ListConversations, ResponseDirective> fromSceneHeld(
      R R, SampleActor.SignedIn actor) {
    return R.messaging
        .listConversations
        .basics
        .システムは参加している会話の一覧を取得する(actor.accountId())
        .interactedBy(actor);
  }

  /**
   * 名前と生の値から、入口で流す（HTTP の層の形）。振る舞いは、生成物の Delegates で、その場で渡す（{@code R} の型の付いた {@code
   * usecaseFrom}。指示の型が付いたまま返る）
   */
  static InteractResult<?, ResponseDirective> fromEntryWith(
      R R,
      SampleActor actor,
      Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> behavior) {
    Optional<Usecase<?, ResponseDirective>> usecase =
        R.usecaseFrom(
            "messaging",
            "listConversations",
            COURSE,
            ENTRY,
            RawValues.empty(),
            new R.Delegates(new R.Delegates.Messaging(behavior)));
    if (usecase.isEmpty()) {
      throw new IllegalStateException("登録に無い: messaging.listConversations");
    }
    return usecase.get().interactedBy(actor);
  }

  /**
   * 名前と生の値から、入口で流す。振る舞いは、生成物の Delegates の {@code Supplier} が作る委譲を、{@link CompletionRecorder}
   * で包んで渡す（完了するたびに、後始末を 1 回呼ぶ）。ユースケースごとの {@code Supplier} を、1 つずつ包む
   */
  static InteractResult<?, ResponseDirective> fromEntryWithCompletion(
      R R,
      SampleActor actor,
      Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> behavior,
      Consumer<? super InteractResult<?, ?>> onComplete) {
    Optional<Usecase<?, ResponseDirective>> usecase =
        R.usecaseFrom(
            "messaging",
            "listConversations",
            COURSE,
            ENTRY,
            RawValues.empty(),
            new R.Delegates(
                new R.Delegates.Messaging(
                    () -> CompletionRecorder.wrap(behavior.get(), onComplete))));
    if (usecase.isEmpty()) {
      throw new IllegalStateException("登録に無い: messaging.listConversations");
    }
    return usecase.get().interactedBy(actor);
  }

  /** 後始末の見本: 終えたユースケースと、結果の種類だけを出す（id と時刻は、毎回変わるので出さない） */
  private static void printCompletion(InteractResult<?, ?> result) {
    String outcome =
        switch (result) {
          case InteractResult.Success<?, ?> success ->
              success.unauthorized() ? "成功（権限が無く、行き先で終えた）" : "成功";
          case InteractResult.Failure<?, ?> failure -> "失敗（" + kindOf(failure.reason()) + "）";
        };
    System.out.println("  後始末: " + result.domain() + "." + result.usecase() + " を終えた。" + outcome);
  }

  private static void print(InteractResult<?, ?> result) {
    var performed = result.performedScenario();
    if (performed.isEmpty()) {
      System.out.println("  通ったシーン: なし");
    }
    for (int i = 0; i < performed.size(); i++) {
      System.out.println("  通ったシーン " + (i + 1) + ": " + describe(performed.get(i)));
    }
    switch (result) {
      case InteractResult.Success<?, ?> success ->
          System.out.println(
              "  結果: 成功"
                  + (success.unauthorized() ? "（権限が無く、行き先で終えた。unauthorized() = true）" : "")
                  + "。着いた所 = "
                  + describe(success.lastSceneContext()));
      case InteractResult.Failure<?, ?> failure -> {
        System.out.println("  結果: 失敗。種類 = " + kindOf(failure.reason()));
        if (failure.reason() instanceof FailureReason.NotImplementedYet(var error)) {
          System.out.println("  getMessage() = " + error.getMessage());
        }
      }
    }
  }

  private static String describe(Context<?, ?> context) {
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
