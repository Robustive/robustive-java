package example.presentation;

import example.dependencies.InMemoryConversationQuery;
import example.domain.actors.SampleActor;
import example.domain.models.AccountId;
import example.domain.repositories.ConversationQuery;
import example.domain.usecases.R;
import example.domain.usecases.ResponseDirective;
import example.domain.usecases.messaging.ListConversationsUsecase.ListConversations;
import example.implementation.behaviors.BehaviorDelegates;
import example.implementation.behaviors.CompletionRecorder;
import example.implementation.behaviors.messaging.ListConversationsBehavior;
import example.implementation.behaviors.messaging.ListConversationsDelegate;
import io.github.robustive.Context;
import io.github.robustive.DelegateMap;
import io.github.robustive.FailureReason;
import io.github.robustive.InteractResult;
import io.github.robustive.RawValues;
import java.util.function.Consumer;

/**
 * 利用側の見本の入口。振る舞いの置き場（{@link DelegateMap}）を組み、要求ごとのサービス（{@link Service}）の {@code trigger} で流す。書いてある
 * 振る舞いで流し、続けて、骨組みのままで流し、権限の無いアクターで流し（表が断る。権限が無いときの行き先（{@code unauthorized}）は、
 * サインインしていない人にだけ、サインインを求めるゴールを返して終える。ほかの人には行き先が無く、権限なしの失敗で終える）、最後に、外から
 * 来た名前で引いて見つからないとき（404）を出す。出すのは、
 * 返ってきた結果から読んだものだけ（毎回変わる id と時刻は出さない）。
 */
public final class Main {

  /** 入口のコース */
  static final String COURSE = "basics";

  /** 入口のシーン */
  static final String ENTRY = "システムは参加している会話の一覧を取得する";

  private Main() {}

  /** 一覧を引く口は、偽物（{@link InMemoryConversationQuery}。決まった 1 件を返す） */
  static final ConversationQuery QUERY = new InMemoryConversationQuery();

  /** 振る舞いに渡す依存（生成物の形の {@code BehaviorDelegates.Deps}。ドメインごとに入れ子） */
  static final BehaviorDelegates.Deps DEPS =
      new BehaviorDelegates.Deps(
          new BehaviorDelegates.Deps.Messaging(new ListConversationsBehavior.Deps(QUERY)));

  /** 本番の組み立て: 生成物の形の口に、依存を渡す。起動のときに、入れ忘れを確かめる */
  static DelegateMap written() {
    var delegateMap = BehaviorDelegates.of(DEPS);
    delegateMap.requireAll(R.FACTORIES);
    return delegateMap;
  }

  /**
   * 骨組みのまま（道具が作った形の、まだ書いていない振る舞い）。書いてあるものと並べるため、別のパッケージに置く（手本の都合）。生成物の
   * {@code BehaviorDelegates} は、書いてあるほうの名前でじかに作るので、ここでは、表を直に組む
   */
  static DelegateMap skeleton() {
    return DelegateMap.builder()
        .put(
            R.Messaging.ListConversations.FACTORY,
            () ->
                new example.implementation.behaviors.messaging.skeleton.ListConversationsDelegate(
                    actor ->
                        new example.implementation.behaviors.messaging.skeleton
                            .ListConversationsBehavior(
                            new example.implementation.behaviors.messaging.skeleton
                                .ListConversationsBehavior.Deps(),
                            actor)))
        .build();
  }

  /** 作り方を、後始末の包み（{@link CompletionRecorder}）で包んで入れる（生成物の表の 1 行を、包んで書き直したもの） */
  static DelegateMap writtenWithCompletion(Consumer<? super InteractResult<?, ?>> onComplete) {
    return DelegateMap.builder()
        .put(
            ListConversations.FACTORY,
            () ->
                CompletionRecorder.wrap(
                    new ListConversationsDelegate(actor ->
                        new ListConversationsBehavior(DEPS.messaging().listConversations(), actor)),
                    onComplete))
        .build();
  }

  public static void main(String[] args) {
    var me = new SampleActor.SignedIn(new AccountId("account-1"));

    System.out.println("[書いてある振る舞い] messaging.listConversations");
    System.out.println(
        "(1) シーン " + COURSE + "." + ENTRY + " から流す（R.Messaging.ListConversations.Basics…）");
    print(fromScene(new Service(written(), me)));
    System.out.println("(2) (1) と同じシーンから、仮想スレッドで流す（interactedByAsync）。結果を待つ");
    print(fromSceneAsync(written(), me));
    System.out.println(
        "(3) 外から来た名前と生の値で、入口 " + COURSE + "/" + ENTRY + " から流す（R.FACTORIES.usecaseFrom）");
    print(fromEntry(new Service(written(), me)));
    System.out.println("(4) (3) と同じ。作り方を CompletionRecorder で包み、完了したときに 1 行出す");
    print(fromEntry(new Service(writtenWithCompletion(Main::printCompletion), me)));

    System.out.println("[骨組みのまま] messaging.listConversations");
    System.out.println("(1) 同じシーンから流す");
    print(fromScene(new Service(skeleton(), me)));
    System.out.println("(2) 同じ入口から流す");
    print(fromEntry(new Service(skeleton(), me)));

    System.out.println("[権限が無い] messaging.listConversations");
    System.out.println(
        "(1) サインインしていない人が、入口 "
            + COURSE
            + "/"
            + ENTRY
            + " から流す。入口は来た値の形だけを見て、始めのシーンを作る。表が断り、振る舞いの unauthorized が、アクター（だれでもない人）を見て返したサインインを求めるゴール（401）で終える");
    print(fromEntry(new Service(written(), new SampleActor.Nobody())));
    System.out.println(
        "(2) 表が許していない種別の人（ゲスト。名義は持つ）が、同じ入口から流す。表が断り、振る舞いの unauthorized は null（行き先なし）を返し、権限なしの失敗（NotAuthorized。403）で終える");
    print(fromEntry(new Service(written(), new SampleActor.Guest(new AccountId("account-2")))));

    System.out.println("[見つからない] 外から来た名前が、一覧に無い");
    System.out.println("(1) messaging.知らない を引く");
    print(new Service(written(), me).handle("messaging", "知らない", COURSE, ENTRY, RawValues.empty()));
  }

  /** シーンから流す（{@code new} の無い形が、流す {@code Usecase} を返す） */
  static InteractResult<ListConversations, ResponseDirective> fromScene(Service service) {
    return service.trigger(R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する());
  }

  /** シーンから、仮想スレッドで流し、結果を待つ */
  static InteractResult<ListConversations, ResponseDirective> fromSceneAsync(
      DelegateMap delegateMap, SampleActor.SignedIn actor) {
    var usecase = R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();
    return usecase.set(delegateMap.get(usecase)).interactedByAsync(actor).join();
  }

  /** 外から来た名前と生の値で、入口から流す（HTTP の層の形） */
  static Service.Response fromEntry(Service service) {
    return service.handle("messaging", "listConversations", COURSE, ENTRY, RawValues.empty());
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

  private static void print(Service.Response response) {
    if (response.result() == null) {
      System.out.println("  状態の番号: " + response.status() + "（ユースケースが見つからない）");
      return;
    }
    print(response.result());
    System.out.println("  状態の番号: " + response.status());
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
    if (context.scene() instanceof ListConversations.Goals.システムは会話の一覧を表示する(var conversations)) {
      text += "（会話 " + conversations.size() + " 件）";
    }
    return context.hasDirective() ? text + "（指示: " + context.directive() + "）" : text;
  }

  private static String kindOf(FailureReason reason) {
    return "FailureReason." + reason.getClass().getSimpleName();
  }
}
