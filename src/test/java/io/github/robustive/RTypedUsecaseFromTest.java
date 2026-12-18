package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.R;
import io.github.robustive.sample.R.Delegates;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import io.github.robustive.sample.SampleAuthorizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * 生成物の形の {@code R}（試験の見本）が持つ、型の付いた {@code usecaseFrom(…, R.Delegates)}。名前で振り分け、見つかったユースケースの
 * {@code Supplier} だけを 1 回呼び、指示の型が付いたまま返す。本物の雛形（robustive-harness-ts の {@code scaffold}）が作る形と同じ
 */
class RTypedUsecaseFromTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final String COUNT = "システムは数を減らす";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  /** 振る舞いを登録していない、素の R */
  private final R R = new R();

  private final AtomicInteger listingCalls = new AtomicInteger();
  private final AtomicInteger countdownCalls = new AtomicInteger();

  /** ユースケースごとに、Supplier を呼んだ回数を数える Delegates */
  private final Delegates counting =
      new Delegates(
          new Delegates.Messaging(() -> {
            listingCalls.incrementAndGet();
            return listing();
          }),
          new Delegates.Sample(() -> {
            countdownCalls.incrementAndGet();
            return new CountdownBehavior();
          }));

  private static ListConversationsBehavior listing() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
  }

  private void assertSupplierCalls(int listing, int countdown) {
    assertThat(listingCalls).hasValue(listing);
    assertThat(countdownCalls).hasValue(countdown);
  }

  private static void assertReachedList(InteractResult<?, ?> result) {
    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
  }

  @Test
  void ドメインかユースケースの名前がnullか_登録に無ければ_空で_Supplierは呼ばない() {
    // ドメインが null、ユースケースが null、登録に無いドメイン、登録に無いユースケース、ほかのドメインのユースケース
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
      assertThat(R.usecaseFrom(name[0], name[1], "basics", ENTRY, RawValues.empty(), counting))
          .as(Arrays.toString(name))
          .isEmpty();
    }
    assertSupplierCalls(0, 0);
  }

  @Test
  void 名前が見つかれば_そのユースケースのSupplierだけを_ちょうど1回呼ぶ() {
    var listed =
        R.usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), counting)
            .orElseThrow();
    assertSupplierCalls(1, 0);
    assertReachedList(listed.interactedBy(actor));
    assertSupplierCalls(1, 0);

    var counted =
        R.usecaseFrom(
                "sample", "countdown", "basics", COUNT, RawValues.of(Map.of("count", 2)), counting)
            .orElseThrow()
            .interactedBy(actor);
    assertThat(counted).isInstanceOf(InteractResult.Success.class);
    assertThat(counted.performedScenario().getLast().scene())
        .isEqualTo(new Countdown.システムは数え終わったことを伝える());
    assertSupplierCalls(1, 1);
  }

  @Test
  void delegatesがnullなら_名前に関わらず_NullPointerException() {
    String[][] names = {
      {"messaging", "listConversations"}, {"知らない", "知らない"}, {null, null},
    };
    for (String[] name : names) {
      assertThatThrownBy(
              () -> R.usecaseFrom(name[0], name[1], "basics", ENTRY, RawValues.empty(), null))
          .as(Arrays.toString(name))
          .isInstanceOf(NullPointerException.class)
          .hasMessageContaining("delegates");
    }
  }

  @Test
  void Supplierがnullを返すと_NullPointerException() {
    var returningNull =
        new Delegates(new Delegates.Messaging(() -> null), new Delegates.Sample(() -> null));

    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                returningNull))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "sample",
                "countdown",
                "basics",
                COUNT,
                RawValues.of(Map.of("count", 2)),
                returningNull))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void Supplierが投げた例外は_そのまま出る() {
    var thrown = new IllegalStateException("作れない");
    var throwing =
        new Delegates(
            new Delegates.Messaging(() -> {
              throw thrown;
            }),
            new Delegates.Sample(() -> {
              throw thrown;
            }));

    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), throwing))
        .isSameAs(thrown);
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "sample", "countdown", "basics", COUNT, RawValues.of(Map.of("count", 2)), throwing))
        .isSameAs(thrown);
  }

  @Test
  void コースかシーンの名前が無くても_作るときは投げず_流すとNoSuchSceneの失敗() {
    var unknownScene =
        R.usecaseFrom(
                "messaging", "listConversations", "basics", "知らない", RawValues.empty(), counting)
            .orElseThrow();
    var unknownCourse =
        R.usecaseFrom("messaging", "listConversations", "知らない", ENTRY, RawValues.empty(), counting)
            .orElseThrow();

    assertThat(unknownScene.scene()).isEqualTo("知らない");
    assertThat(unknownCourse.course()).isEqualTo("知らない");
    for (var usecase : List.of(unknownScene, unknownCourse)) {
      InteractResult<?, ResponseDirective> result = usecase.interactedBy(actor);
      assertThat(result).isInstanceOf(InteractResult.Failure.class);
      assertThat(((InteractResult.Failure<?, ResponseDirective>) result).reason())
          .isInstanceOf(FailureReason.NoSuchScene.class);
      assertThat(result.performedScenario()).isEmpty();
    }
  }

  @Test
  void courseかsceneNameかrawがnullなら_名前が見つかったときだけ_NullPointerException() {
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging", "listConversations", null, ENTRY, RawValues.empty(), counting))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging", "listConversations", "basics", null, RawValues.empty(), counting))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(
            () -> R.usecaseFrom("messaging", "listConversations", "basics", ENTRY, null, counting))
        .isInstanceOf(NullPointerException.class);

    assertThat(R.usecaseFrom("知らない", "listConversations", null, null, null, counting)).isEmpty();
    assertThat(R.usecaseFrom("messaging", "知らない", null, null, null, counting)).isEmpty();
    assertThat(R.usecaseFrom(null, null, null, null, null, counting)).isEmpty();
  }

  @Test
  void 指示の型が付いたまま返り_流した結果の指示を_ResponseDirectiveのまま読める() {
    // 返り値を、指示の型の付いた型で受ける（キャストも @SuppressWarnings も無し）
    Optional<Usecase<?, ResponseDirective>> listing =
        R.usecaseFrom(
            "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), counting);
    // サインインしていない人は、401 の指示で止まる
    InteractResult<?, ResponseDirective> refused =
        listing.orElseThrow().interactedBy(new SampleActor.Guest());
    ResponseDirective unauthorized = refused.performedScenario().getLast().directive();
    assertThat(unauthorized).isEqualTo(new ResponseDirective.responseWith(401));

    InteractResult<?, ResponseDirective> stopped =
        R.usecaseFrom(
                "sample", "countdown", "basics", COUNT, RawValues.of(Map.of("count", 13)), counting)
            .orElseThrow()
            .interactedBy(actor);
    ResponseDirective conflict = stopped.performedScenario().getLast().directive();
    assertThat(conflict).isEqualTo(new ResponseDirective.responseWith(409));
  }

  /** 見本の R と同じ名前で登録し、{@link Robustive.UsecaseFactory} を、型の付いたまま持つ */
  private static final class Direct extends Robustive {
    final UsecaseFactory<ListConversations, ResponseDirective> listConversations =
        register("messaging", "listConversations", Scenario::new, new SampleAuthorizer());
    final UsecaseFactory<Countdown, ResponseDirective> countdown =
        register("sample", "countdown", Scenario::new, new SampleAuthorizer());
  }

  @Test
  void UsecaseFactoryのusecaseFromを直に呼んでsetしたものと_同じ結果() {
    record Run(String domain, String usecase, String sceneName, RawValues raw) {}
    var runs =
        List.of(
            new Run("messaging", "listConversations", ENTRY, RawValues.empty()),
            new Run("sample", "countdown", COUNT, RawValues.of(Map.of("count", 2))),
            new Run("sample", "countdown", COUNT, RawValues.of(Map.of("count", 13))));
    var direct = new Direct();
    List<Object> routedDirectives = new ArrayList<>();

    for (var run : runs) {
      InteractResult<?, ResponseDirective> routed =
          R.usecaseFrom(run.domain(), run.usecase(), "basics", run.sceneName(), run.raw(), counting)
              .orElseThrow()
              .interactedBy(actor);
      InteractResult<?, ResponseDirective> called =
          run.domain().equals("messaging")
              ? direct
                  .listConversations
                  .usecaseFrom("basics", run.sceneName(), run.raw())
                  .set(listing())
                  .interactedBy(actor)
              : direct
                  .countdown
                  .usecaseFrom("basics", run.sceneName(), run.raw())
                  .set(new CountdownBehavior())
                  .interactedBy(actor);

      assertThat(routed.getClass()).as(run.toString()).isEqualTo(called.getClass());
      assertThat(routed.performedScenario())
          .as(run.toString())
          .isEqualTo(List.copyOf(called.performedScenario()));
      assertThat(routed.performedScenario().getLast().directive())
          .as(run.toString())
          .isEqualTo(called.performedScenario().getLast().directive());
      routedDirectives.add(routed.performedScenario().getLast().directive());
    }
    // 比べた中に、指示のある結果が入っている
    assertThat(routedDirectives).contains(new ResponseDirective.responseWith(409));
  }

  @Test
  void Delegatesは_nullのフィールドを断る() {
    assertThatThrownBy(() -> new Delegates(null, new Delegates.Sample(CountdownBehavior::new)))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("messaging");
    assertThatThrownBy(
            () -> new Delegates(new Delegates.Messaging(RTypedUsecaseFromTest::listing), null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("sample");
    assertThatThrownBy(() -> new Delegates.Messaging(null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("listConversations");
    assertThatThrownBy(() -> new Delegates.Sample(null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("countdown");
  }
}
