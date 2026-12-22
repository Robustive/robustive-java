package example.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import example.domain.actors.ActorKind;
import example.domain.actors.SampleActor;
import example.domain.models.AccountId;
import example.domain.models.ConversationSummary;
import example.domain.usecases.R;
import example.domain.usecases.ResponseDirective;
import example.domain.usecases.messaging.ListConversationsAuthorizer;
import example.domain.usecases.messaging.ListConversationsUsecase.ListConversations;
import example.implementation.behaviors.BehaviorDelegates;
import example.implementation.behaviors.messaging.ListConversationsBehavior;
import example.implementation.behaviors.messaging.ListConversationsDelegate;
import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.Course;
import io.github.robustive.DelegateMap;
import io.github.robustive.FailureReason;
import io.github.robustive.InteractResult;
import io.github.robustive.RawValues;
import io.github.robustive.Robustive;
import io.github.robustive.ScenarioDelegateWrapper;
import io.github.robustive.Usecase;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 利用側から、ライブラリを依存として読み、生成物の形のコード（R、ユースケースごとの入れ物、道具が作る委譲、振る舞いの置き場を組む口）で、
 * シナリオを流す
 */
class ConsumerScenarioTest {

  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final String ENTRY = "システムは参加している会話の一覧を取得する";

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  private static ListConversationsDelegate written() {
    return new ListConversationsDelegate(who ->
        new ListConversationsBehavior(new ListConversationsBehavior.Deps(accountId -> MINE), who));
  }

  /** 生成物の形の口（{@code BehaviorDelegates.of(deps)}）で組んだ、振る舞いの表 */
  private static DelegateMap writtenMap() {
    return BehaviorDelegates.of(
        new BehaviorDelegates.Deps(
            new BehaviorDelegates.Deps.Messaging(
                new ListConversationsBehavior.Deps(accountId -> MINE))));
  }

  private static void assertReachedList(InteractResult<?, ?> result) {
    assertThat(result).isInstanceOf(InteractResult.Success.class);
    var success = (InteractResult.Success<?, ?>) result;
    assertThat(success.unauthorized()).isFalse();
    assertThat(success.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.Basics.システムは参加している会話の一覧を取得する(),
            new ListConversations.Goals.システムは会話の一覧を表示する(MINE));
    assertThat(success.lastSceneContext().course()).isEqualTo(Course.goals);
  }

  private Service.Response handle(DelegateMap delegateMap, Actor actor, String usecase) {
    return new Service(delegateMap, actor)
        .handle("messaging", usecase, "basics", ENTRY, RawValues.empty());
  }

  @Test
  void シーンから_triggerで_置き場の振る舞いを渡して_ゴールまで流れる() {
    Usecase<ListConversations, ResponseDirective> usecase =
        R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();

    InteractResult<ListConversations, ResponseDirective> result =
        new Service(writtenMap(), actor).trigger(usecase);

    assertReachedList(result);
    assertThat(result.id()).isEqualTo(usecase.id());
    assertThat(result.domain()).isEqualTo("messaging");
    assertThat(result.usecase()).isEqualTo("listConversations");
  }

  @Test
  void newの有る形はシーンの値_無い形は流すUsecase() {
    Object scene = new R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();
    Object usecase = R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();

    assertThat(scene).isInstanceOf(ListConversations.Basics.class);
    assertThat(usecase).isInstanceOf(Usecase.class);
  }

  @Test
  void 外から来た名前で_入口から流すと_ゴールまで流れ_200() {
    var response = handle(writtenMap(), actor, "listConversations");

    assertThat(response.status()).isEqualTo(200);
    assertReachedList(response.result());
  }

  @Test
  void 入口から流すと_シーンの本体が_アクターの名義で一覧を引く() {
    List<AccountId> asked = new ArrayList<>();
    var delegateMap =
        BehaviorDelegates.of(
            new BehaviorDelegates.Deps(
                new BehaviorDelegates.Deps.Messaging(
                    new ListConversationsBehavior.Deps(accountId -> {
                      asked.add(accountId);
                      return MINE;
                    }))));

    var response = handle(delegateMap, actor, "listConversations");

    assertReachedList(response.result());
    assertThat(asked).containsExactly(ME);
  }

  @Test
  void 外から来た名前が一覧に無ければ_404で_振る舞いは作らない() {
    var made = new ArrayList<String>();
    var delegateMap =
        DelegateMap.builder()
            .put(
                ListConversations.FACTORY,
                () -> {
                  made.add("作った");
                  return written();
                })
            .build();
    var service = new Service(delegateMap, actor);

    assertThat(handle(delegateMap, actor, "知らない")).isEqualTo(new Service.Response(404, null));
    assertThat(service.handle("知らない", "listConversations", "basics", ENTRY, RawValues.empty()))
        .isEqualTo(new Service.Response(404, null));
    assertThat(service.handle(null, null, "basics", ENTRY, RawValues.empty()).status())
        .isEqualTo(404);
    assertThat(made).isEmpty();
  }

  @Test
  void 知らない入口は_シーンが無く_404() {
    var response =
        new Service(writtenMap(), actor)
            .handle("messaging", "listConversations", "basics", "知らない", RawValues.empty());

    assertThat(response.status()).isEqualTo(404);
    assertThat(((InteractResult.Failure<?, ResponseDirective>) response.result()).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 骨組みのままだと_入口から_NotImplementedYetで止まる() {
    var result = handle(Main.skeleton(), actor, "listConversations");

    assertThat(result.status()).isEqualTo(500);
    var reason = ((InteractResult.Failure<?, ?>) result.result()).reason();
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    var error = ((FailureReason.NotImplementedYet) reason).error();
    var where = "messaging.listConversations.endpoints.basics." + ENTRY;
    assertThat(error.where()).isEqualTo(where);
    assertThat(error.getMessage()).startsWith("NotImplementedYet: ").contains(where);
    assertThat(result.result().performedScenario()).isEmpty();
  }

  @Test
  void 骨組みのままだと_シーンから_NotImplementedYetで止まる() {
    var result = Main.fromScene(new Service(Main.skeleton(), actor));

    var reason = ((InteractResult.Failure<?, ?>) result).reason();
    assertThat(((FailureReason.NotImplementedYet) reason).error().where())
        .isEqualTo("messaging.listConversations.basics." + ENTRY);
  }

  @Test
  void サインインしていない人が入口から流すと_表が断り_振る舞いのunauthorizedが返したサインインを求めるゴールで終える() {
    var response = handle(writtenMap(), new SampleActor.Nobody(), "listConversations");

    assertThat(response.status()).isEqualTo(401);
    var success = (InteractResult.Success<?, ResponseDirective>) response.result();
    assertThat(success.unauthorized()).isTrue();
    // 入口は、来た値の形だけを見て、始めのシーンを作る。並びは、そのシーンと、行き先のゴール
    assertThat(success.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.Basics.システムは参加している会話の一覧を取得する(),
            new ListConversations.Goals.サインインしていない場合_システムはサインインを求める());
    ResponseDirective directive = success.lastSceneContext().directive();
    assertThat(directive).isEqualTo(new ResponseDirective.responseWith(401));
  }

  @Test
  void 委譲は_入口と断られたときの行き先を_シーンの名前だけで引き_コースは見ない() {
    var service = new Service(writtenMap(), new SampleActor.Nobody());

    // 来たコースが違っても、名前が合えば、そのシーンの入口と行き先が呼ばれる（D-52）
    var response =
        service.handle("messaging", "listConversations", "alternatives", ENTRY, RawValues.empty());

    assertThat(response.status()).isEqualTo(401);
    var success = (InteractResult.Success<?, ResponseDirective>) response.result();
    assertThat(success.unauthorized()).isTrue();
    assertThat(success.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.Basics.システムは参加している会話の一覧を取得する(),
            new ListConversations.Goals.サインインしていない場合_システムはサインインを求める());

    // 権限の表は、コースと名前の組で引く。表が許している種別でも、コースが違えば断る
    var member =
        new Service(writtenMap(), actor)
            .handle("messaging", "listConversations", "alternatives", ENTRY, RawValues.empty());
    assertThat(((InteractResult.Failure<?, ?>) member.result()).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
  }

  @Test
  void 表が許していない種別の人が入口から流すと_表が断り_行き先が無く_NotAuthorizedで終える() {
    var guest = new AccountId("account-2");
    var response = handle(writtenMap(), new SampleActor.Guest(guest), "listConversations");

    // 権限の行き先がゴールを返すのは、だれでもない人だけ（規約の決まり 11）。ゲストには、行き先が無い
    // 名義は持つが、表が許していない。サインインを求める 401 ではなく、権限なしの 403
    assertThat(response.status()).isEqualTo(403);
    var failure = (InteractResult.Failure<?, ResponseDirective>) response.result();
    assertThat(failure.reason()).isInstanceOf(FailureReason.NotAuthorized.class);
    // 入口は、権限の確かめより先に呼ばれ、来た値の形だけを見て、始めようとしたシーンを作る。並びは、そのシーンだけ
    assertThat(failure.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
  }

  @Test
  void 権限が無く_行き先を書いていなければ_シーンから始めても_NotAuthorized() {
    var refused =
        new Service(Main.skeleton(), new SampleActor.Nobody())
            .trigger(ListConversations.Basics.システムは参加している会話の一覧を取得する());

    assertThat(((InteractResult.Failure<?, ?>) refused).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(refused.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
  }

  @Test
  void 作り方を後始末で包んでも_結果は同じで_後始末は1回_返したのと同じ結果で呼ばれる() {
    List<InteractResult<?, ?>> completed = new ArrayList<>();

    var plain = handle(writtenMap(), actor, "listConversations");
    var wrapped = handle(Main.writtenWithCompletion(completed::add), actor, "listConversations");

    assertReachedList(wrapped.result());
    assertThat(wrapped.result().performedScenario()).isEqualTo(plain.result().performedScenario());
    assertThat(completed).containsExactly(wrapped.result());
  }

  @Test
  void 作り方を後始末で包んでも_権限の確かめと行き先は外れない() {
    List<InteractResult<?, ?>> completed = new ArrayList<>();

    var refused =
        handle(
            Main.writtenWithCompletion(completed::add),
            new SampleActor.Nobody(),
            "listConversations");

    assertThat(((InteractResult.Success<?, ?>) refused.result()).unauthorized()).isTrue();
    assertThat(refused.result().performedScenario().getLast())
        .isEqualTo(
            Context.withDirective(
                new ListConversations.Goals.サインインしていない場合_システムはサインインを求める(),
                new ResponseDirective.responseWith(401)));
    assertThat(completed).containsExactly(refused.result());
  }

  @Test
  void 入れ忘れは_起動のときの確かめで分かる() {
    writtenMap().requireAll(R.FACTORIES);

    var empty = DelegateMap.builder().build();
    assertThatThrownBy(() -> empty.requireAll(R.FACTORIES))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("messaging.listConversations");
    assertThatThrownBy(
            () -> new Service(empty, actor).trigger(ListConversations.Basics.ユーザは会話の一覧を開く()))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void 名前の一覧は_バックエンドにあるものだけ() {
    assertThat(R.FACTORIES.domains()).containsExactly("messaging");
    assertThat(R.FACTORIES.usecasesOf("messaging")).containsExactly("listConversations");
  }

  @Test
  void 振る舞いの中で_実行のidを読める() {
    List<String> ids = new ArrayList<>();
    var delegateMap =
        DelegateMap.builder()
            .put(
                ListConversations.FACTORY,
                () ->
                    new ScenarioDelegateWrapper<>(written()) {
                      @Override
                      public void complete(
                          InteractResult<ListConversations, ResponseDirective> result) {
                        ids.add(Usecase.currentId());
                      }
                    })
            .build();
    var usecase = ListConversations.Basics.システムは参加している会話の一覧を取得する();

    new Service(delegateMap, actor).trigger(usecase);

    assertThat(ids).containsExactly(usecase.id());
  }

  @Test
  void 流れを包む口で_文脈を用意できる() {
    ScopedValue<String> transaction = ScopedValue.newInstance();
    List<String> seen = new ArrayList<>();
    var usecase = ListConversations.Basics.システムは参加している会話の一覧を取得する();

    var result =
        usecase
            .set(
                new ScenarioDelegateWrapper<>(written()) {
                  @Override
                  public void complete(
                      InteractResult<ListConversations, ResponseDirective> result) {
                    seen.add(transaction.get());
                  }
                })
            .interactedBy(
                actor, recursive -> ScopedValue.where(transaction, "tx-1").call(recursive::get));

    assertReachedList(result);
    assertThat(seen).containsExactly("tx-1");
  }

  @Test
  void 上限の既定は100() {
    assertThat(Robustive.stepLimit()).isEqualTo(100);
  }

  @Test
  void 生成物の形のAuthorizerは_種別とコースとシーンの組で答え_知らないenumとnullは断る() {
    assertThat(ListConversationsAuthorizer.canAuthorize(actor, "basics", ENTRY)).isTrue();
    assertThat(ListConversationsAuthorizer.canAuthorize(new SampleActor.Nobody(), "basics", ENTRY))
        .isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(new SampleActor.Guest(ME), "basics", ENTRY))
        .isFalse();
    // 並びに無い組は、許している種別でも断る
    assertThat(ListConversationsAuthorizer.canAuthorize(actor, "alternatives", ENTRY)).isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(actor, "basics", "知らない")).isFalse();

    // Actor#kind は、狭めた型で読める
    ActorKind kind = actor.kind();
    assertThat(kind).isEqualTo(ActorKind.member);

    Actor other = () -> Thread.State.NEW;
    Actor unknown = () -> null;
    assertThat(ListConversationsAuthorizer.canAuthorize(other, "basics", ENTRY)).isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(unknown, "basics", ENTRY)).isFalse();
  }

  @Test
  void アクターのcanAccessPageの既定は_見せない() {
    assertThat(actor.canAccessPage("conversations")).isFalse();
  }

  @Test
  void 仮想スレッドで流しても_同じ結果() {
    var result = Main.fromSceneAsync(writtenMap(), actor);

    assertReachedList(result);
  }
}
