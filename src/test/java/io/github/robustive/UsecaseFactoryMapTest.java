package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsDelegate;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.R;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * {@link UsecaseFactoryMap}（生成物の形の {@code R.FACTORIES}）: 外から来た名前で引き、指示の型が付いたまま返す。名前の重なりは、作るときに断る。
 * 名前の一覧
 */
class UsecaseFactoryMapTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final String COUNT = "システムは数を減らす";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final Authorizer ANYONE = (actor, course, sceneName) -> true;

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  private static ListConversationsDelegate listing() {
    return new ListConversationsDelegate(
        who -> new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE), who));
  }

  @Test
  void ドメインかユースケースの名前がnullか_一覧に無ければ_空() {
    // ドメインが null、ユースケースが null、一覧に無いドメイン、一覧に無いユースケース、ほかのドメインのユースケース
    String[][] names = {
      {null, "listConversations"},
      {"messaging", null},
      {null, null},
      {"知らない", "listConversations"},
      {"messaging", "知らない"},
      {"sample", "知らない"},
      {"messaging", "countdown"},
      {"sample", "listConversations"},
      {"", ""},
    };
    for (String[] name : names) {
      assertThat(R.FACTORIES.usecaseFrom(name[0], name[1], "basics", ENTRY, RawValues.empty()))
          .as(Arrays.toString(name))
          .isEmpty();
    }
  }

  @Test
  void 名前が見つかれば_そのユースケースの入口から始めるUsecaseを作る() {
    var listed =
        R.FACTORIES
            .usecaseFrom("messaging", "listConversations", "basics", ENTRY, RawValues.empty())
            .orElseThrow();

    assertThat(listed.domain()).isEqualTo("messaging");
    assertThat(listed.name()).isEqualTo("listConversations");
    assertThat(listed.startsFromEntry()).isTrue();
    assertThat(listed.course()).isEqualTo("basics");
    assertThat(listed.scene()).isEqualTo(ENTRY);
  }

  /** プロダクトの trigger の形（型引数つき）。{@code Usecase<?, D>} を、キャスト無しで渡せる */
  private static <S extends Scenes, D> InteractResult<S, D> trigger(
      Usecase<S, D> usecase, DelegateMap delegateMap, Actor actor) {
    return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
  }

  @Test
  void 返ったUsecaseを_型引数つきのtriggerに_キャスト無しで渡せ_指示をResponseDirectiveのまま読める() {
    var delegateMap =
        DelegateMap.builder()
            .put(ListConversations.FACTORY, UsecaseFactoryMapTest::listing)
            .put(Countdown.FACTORY, CountdownBehavior::new)
            .build();

    Optional<Usecase<?, ResponseDirective>> listing =
        R.FACTORIES.usecaseFrom(
            "messaging", "listConversations", "basics", ENTRY, RawValues.empty());
    InteractResult<?, ResponseDirective> listed =
        trigger(listing.orElseThrow(), delegateMap, actor);
    assertThat(listed.performedScenario().getLast().scene())
        .isEqualTo(new ListConversations.Goals.システムは会話の一覧を表示する(MINE));

    InteractResult<?, ResponseDirective> stopped =
        trigger(
            R.FACTORIES
                .usecaseFrom(
                    "sample", "countdown", "basics", COUNT, RawValues.of(Map.of("count", 13)))
                .orElseThrow(),
            delegateMap,
            actor);
    ResponseDirective conflict = stopped.performedScenario().getLast().directive();
    assertThat(conflict).isEqualTo(new ResponseDirective.responseWith(409));
  }

  @Test
  void コースかシーンの名前が無くても_作るときは投げず_流すと_名前が無ければNoSuchScene_コースだけ違えば表が断る() {
    var unknownScene =
        R.FACTORIES
            .usecaseFrom("messaging", "listConversations", "basics", "知らない", RawValues.empty())
            .orElseThrow();
    var unknownCourse =
        R.FACTORIES
            .usecaseFrom("messaging", "listConversations", "知らない", ENTRY, RawValues.empty())
            .orElseThrow();

    var delegateMap =
        DelegateMap.builder()
            .put(ListConversations.FACTORY, UsecaseFactoryMapTest::listing)
            .build();
    assertThat(unknownScene.scene()).isEqualTo("知らない");
    assertThat(unknownCourse.course()).isEqualTo("知らない");

    InteractResult<?, ResponseDirective> noScene = trigger(unknownScene, delegateMap, actor);
    assertThat(((InteractResult.Failure<?, ?>) noScene).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(noScene.performedScenario()).isEmpty();

    // 委譲は、シーンの名前だけで入口を引く（D-52）。権限の表が、コースと名前の組で断る
    InteractResult<?, ResponseDirective> otherCourse = trigger(unknownCourse, delegateMap, actor);
    assertThat(((InteractResult.Failure<?, ?>) otherCourse).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(otherCourse.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(new ListConversations.Basics.システムは参加している会話の一覧を取得する());
  }

  @Test
  void courseかsceneNameかrawがnullなら_名前が見つかったときだけ_NullPointerException() {
    assertThatThrownBy(() ->
            R.FACTORIES.usecaseFrom(
                "messaging", "listConversations", null, ENTRY, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() ->
            R.FACTORIES.usecaseFrom(
                "messaging", "listConversations", "basics", null, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () -> R.FACTORIES.usecaseFrom("messaging", "listConversations", "basics", ENTRY, null))
        .isInstanceOf(NullPointerException.class);

    assertThat(R.FACTORIES.usecaseFrom("知らない", "listConversations", null, null, null)).isEmpty();
    assertThat(R.FACTORIES.usecaseFrom("messaging", "知らない", null, null, null)).isEmpty();
    assertThat(R.FACTORIES.usecaseFrom(null, null, null, null, null)).isEmpty();
  }

  @Test
  void UsecaseFactoryのusecaseFromを直に呼んだものと_同じ結果() {
    record Run(String domain, String usecase, String sceneName, RawValues raw) {}
    var runs =
        List.of(
            new Run("messaging", "listConversations", ENTRY, RawValues.empty()),
            new Run("sample", "countdown", COUNT, RawValues.of(Map.of("count", 2))),
            new Run("sample", "countdown", COUNT, RawValues.of(Map.of("count", 13))));
    var delegateMap =
        DelegateMap.builder()
            .put(ListConversations.FACTORY, UsecaseFactoryMapTest::listing)
            .put(Countdown.FACTORY, CountdownBehavior::new)
            .build();
    List<Object> routedDirectives = new ArrayList<>();

    for (var run : runs) {
      InteractResult<?, ResponseDirective> routed =
          trigger(
              R.FACTORIES
                  .usecaseFrom(run.domain(), run.usecase(), "basics", run.sceneName(), run.raw())
                  .orElseThrow(),
              delegateMap,
              actor);
      InteractResult<?, ResponseDirective> called =
          run.domain().equals("messaging")
              ? ListConversations.FACTORY
                  .usecaseFrom("basics", run.sceneName(), run.raw())
                  .set(listing())
                  .interactedBy(actor)
              : Countdown.FACTORY
                  .usecaseFrom("basics", run.sceneName(), run.raw())
                  .set(new CountdownBehavior())
                  .interactedBy(actor);

      assertThat(routed.getClass()).as(run.toString()).isEqualTo(called.getClass());
      assertThat(routed.performedScenario())
          .as(run.toString())
          .isEqualTo(List.copyOf(called.performedScenario()));
      routedDirectives.add(routed.performedScenario().getLast().directive());
    }
    // 比べた中に、指示のある結果が入っている
    assertThat(routedDirectives).contains(new ResponseDirective.responseWith(409));
  }

  @Test
  void 名前の一覧は_並べた順で_変えられない() {
    assertThat(R.FACTORIES.domains()).containsExactly("messaging", "sample");
    assertThat(R.FACTORIES.usecasesOf("messaging")).containsExactly("listConversations");
    assertThat(R.FACTORIES.usecasesOf("sample")).containsExactly("countdown", "relay");
    assertThat(R.FACTORIES.usecasesOf("知らない")).isEmpty();
    assertThat(R.FACTORIES.usecasesOf(null)).isEmpty();
    assertThatThrownBy(() -> R.FACTORIES.domains().add("x"))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> R.FACTORIES.usecasesOf("sample").add("x"))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void 同じ名前のユースケースが2つあれば_作るときに投げる() {
    var copy = UsecaseFactory.<Countdown, ResponseDirective>of("sample", "countdown", ANYONE);

    assertThatThrownBy(() -> UsecaseFactoryMap.of(Countdown.FACTORY, copy))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("sample.countdown");
    // 同じ FACTORY を 2 回並べても、投げる
    assertThatThrownBy(() -> UsecaseFactoryMap.of(Countdown.FACTORY, Countdown.FACTORY))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void ドメインが違えば_同じユースケースの名前を並べられる() {
    var ab = UsecaseFactory.<Countdown, ResponseDirective>of("a", "b", ANYONE);
    var cb = UsecaseFactory.<Countdown, ResponseDirective>of("c", "b", ANYONE);

    var map = UsecaseFactoryMap.of(ab, cb);

    assertThat(map.domains()).containsExactly("a", "c");
    assertThat(map.usecasesOf("a")).containsExactly("b");
    assertThat(map.usecasesOf("c")).containsExactly("b");
    assertThat(map.usecaseFrom("c", "b", "basics", "x", RawValues.empty()).orElseThrow().domain())
        .isEqualTo("c");
  }

  @Test
  void nullは並べられない_空の一覧は作れる() {
    assertThatThrownBy(() -> UsecaseFactoryMap.of(Countdown.FACTORY, null))
        .isInstanceOf(NullPointerException.class);

    var empty = UsecaseFactoryMap.<ResponseDirective>of();
    assertThat(empty.domains()).isEmpty();
    assertThat(empty.usecaseFrom("sample", "countdown", "basics", COUNT, RawValues.empty()))
        .isEmpty();
  }
}
