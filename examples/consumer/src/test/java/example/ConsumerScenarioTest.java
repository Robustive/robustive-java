package example;

import static org.assertj.core.api.Assertions.assertThat;

import example.messaging.AccountId;
import example.messaging.ConversationSummary;
import example.messaging.ListConversations;
import example.messaging.ListConversationsBehavior;
import example.messaging.ListConversationsScenario;
import example.messaging.ListConversationsSkeleton;
import example.messaging.ResponseDirective;
import example.messaging.SampleActor;
import example.messaging.SampleActorKind;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.Course;
import io.github.robustive.FailureReason;
import io.github.robustive.InteractResult;
import io.github.robustive.RawValues;
import io.github.robustive.Scenario;
import io.github.robustive.Usecase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 利用側から、ライブラリを依存として読み、生成物の形のコード（R、コースの型、振る舞いの枠）で、シナリオを流す */
class ConsumerScenarioTest {

  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final String ENTRY = "システムは参加している会話の一覧を取得する";

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  private static ListConversationsBehavior written() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(accountId -> MINE));
  }

  private static void assertReachedList(InteractResult<?, ?> result) {
    assertThat(result).isInstanceOf(InteractResult.Success.class);
    var success = (InteractResult.Success<?, ?>) result;
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.lastSceneContext().course()).isEqualTo(Course.goals);
  }

  @Test
  void シーンから_setで渡した振る舞いで_ゴールまで流れる() {
    var R = new R();

    Usecase<ListConversations, ResponseDirective> usecase =
        R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(ME);
    InteractResult<ListConversations, ResponseDirective> result =
        usecase.set(written()).interactedBy(actor);

    assertReachedList(result);
    assertThat(result.id()).isEqualTo(usecase.id());
    assertThat(result.domain()).isEqualTo("messaging");
    assertThat(result.usecase()).isEqualTo("listConversations");
  }

  @Test
  void シーンから_Scenarioを継いだクラスが持つ振る舞いで_setせずにゴールまで流れる() {
    InteractResult<ListConversations, ResponseDirective> result =
        Main.fromSceneHeld(Main.holding(written()), actor);

    assertReachedList(result);
  }

  @Test
  void 入口から_Delegatesでその場で渡した振る舞いで_ゴールまで流れる() {
    var R = new R();

    InteractResult<?, ?> result = Main.fromEntryWith(R, actor, ConsumerScenarioTest::written);

    assertReachedList(result);
  }

  @Test
  void Delegatesで渡した振る舞いは_Scenarioが持つ振る舞いと入れ替わる() {
    var plain =
        new R()
            .usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                new R.Delegates(new R.Delegates.Messaging(ConsumerScenarioTest::written)))
            .orElseThrow();
    assertReachedList(plain.interactedBy(actor));

    InteractResult<?, ResponseDirective> overridden =
        Main.holding(written())
            .usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                new R.Delegates(new R.Delegates.Messaging(ListConversationsSkeleton::new)))
            .orElseThrow()
            .interactedBy(actor);
    assertThat(((InteractResult.Failure<?, ResponseDirective>) overridden).reason())
        .isInstanceOf(FailureReason.NotImplementedYet.class);
  }

  @Test
  void Rの型の付いたusecaseFromは_指示をResponseDirectiveのまま読める_知らない名前は空() {
    // 返り値を、指示の型の付いた型で受ける（キャストも @SuppressWarnings も無し）
    // サインインしていない人は、入口が返した 401 の指示で止まる
    InteractResult<?, ResponseDirective> refused =
        Main.fromEntryWith(new R(), new SampleActor.Nobody(), ConsumerScenarioTest::written);

    ResponseDirective directive = refused.performedScenario().getLast().directive();
    assertThat(directive).isEqualTo(new ResponseDirective.responseWith(401));

    var delegates = new R.Delegates(new R.Delegates.Messaging(ConsumerScenarioTest::written));
    assertThat(
            new R().usecaseFrom("messaging", "知らない", "basics", ENTRY, RawValues.empty(), delegates))
        .isEmpty();
    assertThat(new R().usecaseFrom(null, null, "basics", ENTRY, RawValues.empty(), delegates))
        .isEmpty();
  }

  @Test
  void 知らない入口は_シーンが無い() {
    var R = new R();
    var delegates = new R.Delegates(new R.Delegates.Messaging(ConsumerScenarioTest::written));

    var result =
        R.usecaseFrom(
                "messaging", "listConversations", "basics", "知らない", RawValues.empty(), delegates)
            .orElseThrow()
            .interactedBy(actor);

    assertThat(((InteractResult.Failure<?, ResponseDirective>) result).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(
            R.usecaseFrom(
                "知らない", "listConversations", "basics", ENTRY, RawValues.empty(), delegates))
        .isEmpty();
  }

  @Test
  void 骨組みのままだと_入口から_NotImplementedYetで止まる() {
    var result = Main.fromEntryWith(new R(), actor, ListConversationsSkeleton::new);

    assertThat(result).isInstanceOf(InteractResult.Failure.class);
    var reason = ((InteractResult.Failure<?, ?>) result).reason();
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    var error = ((FailureReason.NotImplementedYet) reason).error();
    var where = "messaging.listConversations.endpoints.basics." + ENTRY;
    assertThat(error.where()).isEqualTo(where);
    assertThat(error.getMessage()).startsWith("NotImplementedYet: ").contains(where);
    assertThat(result.performedScenario()).isEmpty();
  }

  @Test
  void 骨組みのままだと_シーンから_NotImplementedYetで止まる() {
    var result = Main.fromScene(new R(), actor, new ListConversationsSkeleton());

    var reason = ((InteractResult.Failure<?, ?>) result).reason();
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.basics." + ENTRY);
  }

  @Test
  void Scenarioが持つ振る舞いより_あとからsetしたものが勝つ() {
    var R = Main.holding(new ListConversationsSkeleton());

    var result =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(written())
            .interactedBy(actor);

    assertReachedList(result);
  }

  @Test
  void completeは_ちょうど1回_返したのと同じ結果で呼ばれる() {
    List<InteractResult<?, ?>> completed = new ArrayList<>();
    R.Requirements requirements =
        R.Requirements.plain()
            .withMessaging(messaging ->
                messaging.withListConversations((domain, usecase, id) ->
                    new Scenario<>(domain, usecase, id) {
                      @Override
                      public void complete(
                          InteractResult<ListConversations, ResponseDirective> result) {
                        completed.add(result);
                        super.complete(result);
                      }
                    }));
    var R = new R(requirements);

    var success =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(written())
            .interactedBy(actor);
    assertThat(completed).hasSize(1);
    assertThat(completed.getLast()).isSameAs(success);

    var forbidden =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(written())
            .interactedBy(new SampleActor.Nobody());
    assertThat(((InteractResult.Success<?, ?>) forbidden).unauthorized()).isTrue();
    assertThat(forbidden.performedScenario().getLast().scene())
        .isEqualTo(new ListConversations.権限が無い場合_システムはエラー画面を表示する());
    assertThat(completed).hasSize(2);
    assertThat(completed.getLast()).isSameAs(forbidden);

    // 骨組みは、行き先（unauthorized）を書いていないので、断る
    var refused =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListConversationsSkeleton())
            .interactedBy(new SampleActor.Nobody());
    assertThat(((InteractResult.Failure<?, ?>) refused).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(completed).hasSize(3);
    assertThat(completed.getLast()).isSameAs(refused);
  }

  @Test
  void サインインしていない人が入口から流すと_入口がサインインを求めるゴールを返し_表を通らずに終える() {
    InteractResult<?, ResponseDirective> result =
        Main.fromEntryWith(new R(), new SampleActor.Nobody(), ConsumerScenarioTest::written);

    var success = (InteractResult.Success<?, ResponseDirective>) result;
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(new ListConversations.サインインしていない場合_システムはサインインを求める());
    assertThat(success.lastSceneContext().directive())
        .isEqualTo(new ResponseDirective.responseWith(401));
  }

  @Test
  void 表が許していない種別の人が入口から流すと_表が断り_振る舞いのunauthorizedが返したゴールで終える() {
    var guest = new AccountId("account-2");
    InteractResult<?, ResponseDirective> result =
        Main.fromEntryWith(new R(), new SampleActor.Guest(guest), ConsumerScenarioTest::written);

    var success = (InteractResult.Success<?, ResponseDirective>) result;
    assertThat(success.unauthorized()).isTrue();
    var forbidden = new ListConversations.権限が無い場合_システムはエラー画面を表示する();
    // 入口は、権限の確かめより先に呼ばれ、アクターから名義を足して、始めようとしたシーンを作る。並びは、そのシーンと、行き先のゴール
    assertThat(success.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(new ListConversations.システムは参加している会話の一覧を取得する(guest), forbidden);
    assertThat(success.lastSceneContext().directive())
        .isEqualTo(new ResponseDirective.responseWith(403));
  }

  @Test
  void 権限が無く_行き先を書いていなければ_シーンから始めても_NotAuthorized() {
    var refused =
        new R()
            .messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListConversationsSkeleton())
            .interactedBy(new SampleActor.Nobody());
    assertThat(((InteractResult.Failure<?, ?>) refused).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(refused.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(new ListConversations.システムは参加している会話の一覧を取得する(ME));
  }

  @Test
  void DelegatesのSupplierを後始末で包んでも_結果は同じで_後始末は1回_返したのと同じ結果で呼ばれる() {
    List<InteractResult<?, ?>> completed = new ArrayList<>();

    var plain = Main.fromEntryWith(new R(), actor, ConsumerScenarioTest::written);
    var wrapped =
        Main.fromEntryWithCompletion(new R(), actor, ConsumerScenarioTest::written, completed::add);

    assertReachedList(wrapped);
    assertThat(wrapped.performedScenario()).isEqualTo(plain.performedScenario());
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(wrapped);
  }

  @Test
  void DelegatesのSupplierを後始末で包んでも_権限の確かめと行き先は外れない() {
    List<InteractResult<?, ?>> completed = new ArrayList<>();

    var refused =
        Main.fromEntryWithCompletion(
            new R(), new SampleActor.Guest(ME), ConsumerScenarioTest::written, completed::add);

    assertThat(((InteractResult.Success<?, ?>) refused).unauthorized()).isTrue();
    assertThat(refused.performedScenario().getLast())
        .isEqualTo(
            Context.withDirective(
                new ListConversations.権限が無い場合_システムはエラー画面を表示する(),
                new ResponseDirective.responseWith(403)));
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(refused);
  }

  @Test
  void DelegatesのSupplierを後始末で包んでも_骨組みのままならNotImplementedYetで止まる() {
    List<InteractResult<?, ?>> completed = new ArrayList<>();

    var result =
        Main.fromEntryWithCompletion(
            new R(), actor, ListConversationsSkeleton::new, completed::add);

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.NotImplementedYet.class);
    assertThat(completed).containsExactly(result);
  }

  @Test
  void 見本のSampleAuthorizerは_種別ごとに答え_知らないenumとnullは断る() {
    var authorizer = new SampleAuthorizer();
    assertThat(authorizer.canAuthorize(actor, "basics", ENTRY)).isTrue();
    assertThat(authorizer.canAuthorize(new SampleActor.Nobody(), "basics", ENTRY)).isFalse();
    assertThat(authorizer.canAuthorize(new SampleActor.Guest(ME), "basics", ENTRY)).isFalse();

    // Actor#kind は、狭めた型で読める
    SampleActorKind kind = actor.kind();
    assertThat(kind).isEqualTo(SampleActorKind.MEMBER);

    Actor other = () -> Thread.State.NEW;
    Actor unknown = () -> null;
    assertThat(authorizer.canAuthorize(other, "basics", ENTRY)).isFalse();
    assertThat(authorizer.canAuthorize(unknown, "basics", ENTRY)).isFalse();
  }

  @Test
  void 仮想スレッドで流しても_同じ結果() {
    var result = Main.fromSceneAsync(new R(), actor, written());

    assertReachedList(result);
  }

  @Test
  void Scenarioを継いだクラスは_委譲を持つ() {
    var behavior = written();
    var scenario =
        new ListConversationsScenario("messaging", "listConversations", "id-1", behavior);

    assertThat(scenario.delegate()).isSameAs(behavior);
  }
}
