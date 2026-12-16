package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.R;
import io.github.robustive.sample.R.Delegates;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * {@link ScenarioDelegateWrapper}: 委譲を包む土台。上書きしないメソッドは、引数と結果と例外を、そのまま中と行き来させる。既定の実装に
 * すり替わらない
 */
class ScenarioDelegateWrapperTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  /** 何も上書きしない包み */
  private static final class Plain<S extends Scene, D> extends ScenarioDelegateWrapper<S, D> {
    Plain(ScenarioDelegate<S, D> wrapped) {
      super(wrapped);
    }
  }

  /** {@code complete} だけ上書きし、中を呼んだあとに、記録する包み */
  private static final class RecordingCompletion<S extends Scene, D>
      extends ScenarioDelegateWrapper<S, D> {
    private final List<String> log;

    RecordingCompletion(ScenarioDelegate<S, D> wrapped, List<String> log) {
      super(wrapped);
      this.log = log;
    }

    @Override
    public void complete(InteractResult<S, D> result) {
      super.complete(result);
      log.add("足した処理");
    }
  }

  /** 受けた引数を書き留め、決めた値を返すか、決めた例外を投げる委譲 */
  private static final class Spy implements ScenarioDelegate<ListConversations, ResponseDirective> {
    final List<Object> args = new ArrayList<>();
    Context<ListConversations, ResponseDirective> nextReturns;
    Context<ListConversations, ResponseDirective> entryReturns;
    boolean authorizeReturns;
    Exception throwsFromNext;
    Exception throwsFromEntry;
    RuntimeException throwsFromAuthorize;
    RuntimeException throwsFromComplete;
    int completeCalls;

    @Override
    public Context<ListConversations, ResponseDirective> next(
        Context<ListConversations, ResponseDirective> to,
        Actor actor,
        Scenario<ListConversations, ResponseDirective> scenario)
        throws Exception {
      args.addAll(List.of(to, actor, scenario));
      if (throwsFromNext != null) {
        throw throwsFromNext;
      }
      return nextReturns;
    }

    @Override
    public Context<ListConversations, ResponseDirective> entry(
        String course,
        String sceneName,
        RawValues raw,
        Actor actor,
        Scenario<ListConversations, ResponseDirective> scenario)
        throws Exception {
      args.addAll(List.of(course, sceneName, raw, actor, scenario));
      if (throwsFromEntry != null) {
        throw throwsFromEntry;
      }
      return entryReturns;
    }

    @Override
    public boolean authorize(Actor actor, String domain, String usecase) {
      args.addAll(List.of(actor, domain, usecase));
      if (throwsFromAuthorize != null) {
        throw throwsFromAuthorize;
      }
      return authorizeReturns;
    }

    @Override
    public void complete(InteractResult<ListConversations, ResponseDirective> result) {
      args.add(result);
      completeCalls++;
      if (throwsFromComplete != null) {
        throw throwsFromComplete;
      }
    }
  }

  /**
   * 一覧の振る舞いに、{@code complete} で記録することを足した、利用側の委譲（包みを使わずに、手で全部を書いたもの。比べる元）
   */
  private static final class ListingWithCompletion
      implements ScenarioDelegate<ListConversations, ResponseDirective> {
    private final ListConversationsBehavior behavior =
        new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
    private final List<String> log;

    ListingWithCompletion(List<String> log) {
      this.log = log;
    }

    @Override
    public Context<ListConversations, ResponseDirective> next(
        Context<ListConversations, ResponseDirective> to,
        Actor actor,
        Scenario<ListConversations, ResponseDirective> scenario)
        throws Exception {
      return behavior.next(to, actor, scenario);
    }

    @Override
    public Context<ListConversations, ResponseDirective> entry(
        String course,
        String sceneName,
        RawValues raw,
        Actor actor,
        Scenario<ListConversations, ResponseDirective> scenario)
        throws Exception {
      return behavior.entry(course, sceneName, raw, actor, scenario);
    }

    @Override
    public boolean authorize(Actor actor, String domain, String usecase) {
      return behavior.authorize(actor, domain, usecase);
    }

    @Override
    public void complete(InteractResult<ListConversations, ResponseDirective> result) {
      log.add("中の complete");
    }
  }

  private static Scenario<ListConversations, ResponseDirective> scenario() {
    return new Scenario<>("messaging", "listConversations", "id-1");
  }

  private static InteractResult<ListConversations, ResponseDirective> refusedResult() {
    var at = Instant.parse("2026-12-16T00:00:00Z");
    return new InteractResult.Failure<>(
        "id-1",
        "messaging",
        "listConversations",
        new SampleActor.Nobody(),
        List.of(),
        at,
        at,
        Duration.ZERO,
        new FailureReason.NotAuthorized());
  }

  /** 型の引数つきの包み方（{@code DelegateProvider} を包むときと、{@code R.Delegates} の {@code Supplier} を包むときに使う） */
  private static <S extends Scene, D> ScenarioDelegate<S, D> wrap(
      ScenarioDelegate<S, D> inner, List<String> log) {
    return new RecordingCompletion<>(inner, log);
  }

  // 1. 引数と返り値を、同じもののまま、中と行き来させる

  @Test
  void nextは_引数をそのまま中へ渡し_中の返り値をそのまま返す() throws Exception {
    var spy = new Spy();
    spy.nextReturns = Context.just(new ListConversations.システムは会話の一覧を表示する(MINE));
    var to =
        Context.<ListConversations, ResponseDirective>just(
            new ListConversations.システムは参加している会話の一覧を取得する(ME));
    var scenario = scenario();

    var returned = new Plain<>(spy).next(to, actor, scenario);

    assertThat(returned).isSameAs(spy.nextReturns);
    assertThat(spy.args).hasSize(3);
    assertThat(spy.args.get(0)).isSameAs(to);
    assertThat(spy.args.get(1)).isSameAs(actor);
    assertThat(spy.args.get(2)).isSameAs(scenario);
  }

  @Test
  void entryは_引数をそのまま中へ渡し_中の返り値をそのまま返す() throws Exception {
    var spy = new Spy();
    spy.entryReturns = Context.just(new ListConversations.システムは参加している会話の一覧を取得する(ME));
    var course = new String("basics");
    var sceneName = new String(ENTRY);
    var raw = RawValues.of(Map.of("k", "v"));
    var scenario = scenario();

    var returned = new Plain<>(spy).entry(course, sceneName, raw, actor, scenario);

    assertThat(returned).isSameAs(spy.entryReturns);
    assertThat(spy.args).hasSize(5);
    assertThat(spy.args.get(0)).isSameAs(course);
    assertThat(spy.args.get(1)).isSameAs(sceneName);
    assertThat(spy.args.get(2)).isSameAs(raw);
    assertThat(spy.args.get(3)).isSameAs(actor);
    assertThat(spy.args.get(4)).isSameAs(scenario);
  }

  @Test
  void authorizeは_引数をそのまま中へ渡し_中の返り値をそのまま返す() {
    var spy = new Spy();
    var domain = new String("messaging");
    var usecase = new String("listConversations");

    spy.authorizeReturns = true;
    assertThat(new Plain<>(spy).authorize(actor, domain, usecase)).isTrue();
    spy.authorizeReturns = false;
    assertThat(new Plain<>(spy).authorize(actor, domain, usecase)).isFalse();

    assertThat(spy.args).hasSize(6);
    assertThat(spy.args.get(0)).isSameAs(actor);
    assertThat(spy.args.get(1)).isSameAs(domain);
    assertThat(spy.args.get(2)).isSameAs(usecase);
  }

  @Test
  void completeは_結果をそのまま中へ渡す() {
    var spy = new Spy();
    var result = refusedResult();

    new Plain<>(spy).complete(result);

    assertThat(spy.completeCalls).isEqualTo(1);
    assertThat(spy.args).hasSize(1);
    assertThat(spy.args.getFirst()).isSameAs(result);
  }

  // 2. 中が投げた例外は、そのまま通る

  @Test
  void nextで中が投げた検査例外は_そのまま通る() {
    var spy = new Spy();
    spy.throwsFromNext = new Exception("next で失敗");
    var to =
        Context.<ListConversations, ResponseDirective>just(
            new ListConversations.システムは参加している会話の一覧を取得する(ME));

    assertThatThrownBy(() -> new Plain<>(spy).next(to, actor, scenario()))
        .isSameAs(spy.throwsFromNext);
  }

  @Test
  void entryで中が投げた検査例外とSceneNotFoundは_そのまま通る() {
    var spy = new Spy();
    spy.throwsFromEntry = new Exception("entry で失敗");
    assertThatThrownBy(
            () -> new Plain<>(spy).entry("basics", ENTRY, RawValues.empty(), actor, scenario()))
        .isSameAs(spy.throwsFromEntry);

    spy.throwsFromEntry = new SceneNotFound("messaging.listConversations.endpoints.basics.知らない");
    assertThatThrownBy(
            () -> new Plain<>(spy).entry("basics", "知らない", RawValues.empty(), actor, scenario()))
        .isSameAs(spy.throwsFromEntry);
  }

  @Test
  void authorizeとcompleteで中が投げた例外は_そのまま通る() {
    var spy = new Spy();
    spy.throwsFromAuthorize = new IllegalStateException("authorize で失敗");
    spy.throwsFromComplete = new IllegalStateException("complete で失敗");

    assertThatThrownBy(() -> new Plain<>(spy).authorize(actor, "messaging", "listConversations"))
        .isSameAs(spy.throwsFromAuthorize);
    assertThatThrownBy(() -> new Plain<>(spy).complete(refusedResult()))
        .isSameAs(spy.throwsFromComplete);
  }

  // 3. 既定の実装に、すり替わらない

  @Test
  void 中のauthorizeがfalseなら_包んだものもfalse_既定のtrueにならない() {
    var spy = new Spy();
    spy.authorizeReturns = false;

    assertThat(new Plain<>(spy).authorize(actor, "messaging", "listConversations")).isFalse();
  }

  @Test
  void 中のentryが成功するなら_包んだものも成功し_既定のSceneNotFoundにならない() {
    var spy = new Spy();
    spy.entryReturns = Context.just(new ListConversations.システムは参加している会話の一覧を取得する(ME));

    assertThatCode(() ->
            assertThat(
                    new Plain<>(spy).entry("basics", ENTRY, RawValues.empty(), actor, scenario()))
                .isSameAs(spy.entryReturns))
        .doesNotThrowAnyException();
  }

  @Test
  void 中のcompleteが呼ばれ_既定の何もしないにならない() {
    var spy = new Spy();

    new Plain<>(spy).complete(refusedResult());

    assertThat(spy.completeCalls).isEqualTo(1);
  }

  // 4. complete だけ上書きして、Usecase に set して流す

  @Test
  void completeだけ上書きして流すと_成功のとき_もとと同じ結果で_中のcompleteと足した処理が1回ずつこの順で呼ばれる() {
    var R = new R();
    List<String> plainLog = new ArrayList<>();
    var plain =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListingWithCompletion(plainLog))
            .interactedBy(actor);

    List<String> log = new ArrayList<>();
    var wrapped =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new RecordingCompletion<>(new ListingWithCompletion(log), log))
            .interactedBy(actor);

    assertThat(plain).isInstanceOf(InteractResult.Success.class);
    assertThat(wrapped).isInstanceOf(InteractResult.Success.class);
    assertThat(wrapped.performedScenario()).isEqualTo(plain.performedScenario());
    assertThat(wrapped.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(plainLog).containsExactly("中の complete");
    assertThat(log).containsExactly("中の complete", "足した処理");
  }

  @Test
  void completeだけ上書きして流すと_権限が無いとき_もとと同じNotAuthorizedで_中のcompleteと足した処理が1回ずつこの順で呼ばれる() {
    var R = new R();
    var nobody = new SampleActor.Nobody();
    var plain =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new ListingWithCompletion(new ArrayList<>()))
            .interactedBy(nobody);

    List<String> log = new ArrayList<>();
    var wrapped =
        R.messaging
            .listConversations
            .basics
            .システムは参加している会話の一覧を取得する(ME)
            .set(new RecordingCompletion<>(new ListingWithCompletion(log), log))
            .interactedBy(nobody);

    assertThat(((InteractResult.Failure<?, ?>) plain).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(((InteractResult.Failure<?, ?>) wrapped).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(wrapped.performedScenario()).isEqualTo(plain.performedScenario()).isEmpty();
    assertThat(log).containsExactly("中の complete", "足した処理");
  }

  @Test
  void 入口から流しても_中のentryで進み_足した処理が呼ばれる() {
    List<String> log = new ArrayList<>();
    var result =
        new R()
            .usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                (domain, usecase) -> new RecordingCompletion<>(new ListingWithCompletion(log), log))
            .orElseThrow()
            .interactedBy(actor);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario().getLast().scene())
        .isEqualTo(new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(log).containsExactly("中の complete", "足した処理");
  }

  // 5. null の委譲は断る

  @Test
  void nullの委譲を渡すと_NullPointerException() {
    assertThatThrownBy(() -> new Plain<ListConversations, ResponseDirective>(null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("wrapped");
  }

  // 6. ScenarioDelegate にメソッドが足されたときに、回し忘れを落とす

  @Test
  void ScenarioDelegateの全部のメソッドを_自分で宣言している() {
    var methods =
        Arrays.stream(ScenarioDelegate.class.getMethods())
            .filter(method -> !Modifier.isStatic(method.getModifiers()))
            .toList();
    assertThat(methods)
        .extracting(Method::getName)
        .contains("next", "entry", "authorize", "complete");

    for (Method method : methods) {
      assertThatCode(
              () -> {
                Method declared =
                    ScenarioDelegateWrapper.class.getDeclaredMethod(
                        method.getName(), method.getParameterTypes());
                assertThat(Modifier.isAbstract(declared.getModifiers()))
                    .as("%s は、中へ回す実装を持つ", method.getName())
                    .isFalse();
                assertThat(Modifier.isPublic(declared.getModifiers()))
                    .as("%s は、公開", method.getName())
                    .isTrue();
              })
          .as(
              "ScenarioDelegate#%s を、ScenarioDelegateWrapper が中へ回していない（既定の実装にすり替わる）",
              method.getName())
          .doesNotThrowAnyException();
    }
  }

  // 7. 全部のユースケースの委譲を、包む

  @Test
  void 手で書いたDelegateProviderを_型の引数つきのwrapで包んだproviderで_ライブラリの口で流すと_足した処理が呼ばれる() {
    DelegateProvider inner =
        (domain, usecase) ->
            switch (domain + "." + usecase) {
              case "messaging.listConversations" ->
                  new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
              case "sample.countdown" -> new CountdownBehavior();
              default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
            };
    List<String> log = new ArrayList<>();
    // 1 か所で、全部のユースケースの委譲を包む（委譲の型は ScenarioDelegate<?, ?> のまま。wrap の型の引数は、捕まえた型になる）
    DelegateProvider wrapped = (domain, usecase) -> wrap(inner.delegateFor(domain, usecase), log);

    var listed =
        new R()
            .usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), wrapped)
            .orElseThrow()
            .interactedBy(actor);
    assertThat(listed).isInstanceOf(InteractResult.Success.class);
    assertThat(listed.performedScenario().getLast().scene())
        .isEqualTo(new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(log).containsExactly("足した処理");

    var refused =
        new R()
            .usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), wrapped)
            .orElseThrow()
            .interactedBy(new SampleActor.Nobody());
    assertThat(((InteractResult.Failure<?, ?>) refused).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(log).containsExactly("足した処理", "足した処理");
  }

  @Test
  void DelegatesのSupplierを1つずつwrapで包み_Rの型の付いたusecaseFromで流すと_足した処理が呼ばれる() {
    List<String> log = new ArrayList<>();
    // R.Delegates は DelegateProvider でないので、ユースケースごとの Supplier を、1 つずつ包む
    var delegates =
        new Delegates(
            new Delegates.Messaging(() ->
                wrap(
                    new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE)),
                    log)),
            new Delegates.Sample(() -> wrap(new CountdownBehavior(), log)));

    InteractResult<?, ResponseDirective> listed =
        new R()
            .usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), delegates)
            .orElseThrow()
            .interactedBy(actor);
    assertThat(listed).isInstanceOf(InteractResult.Success.class);
    assertThat(listed.performedScenario().getLast().scene())
        .isEqualTo(new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(log).containsExactly("足した処理");

    InteractResult<?, ResponseDirective> refused =
        new R()
            .usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), delegates)
            .orElseThrow()
            .interactedBy(new SampleActor.Nobody());
    assertThat(((InteractResult.Failure<?, ResponseDirective>) refused).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
    assertThat(log).containsExactly("足した処理", "足した処理");

    // ほかのユースケースも、同じ包みが付く。指示は、ResponseDirective の型のまま読める
    InteractResult<?, ResponseDirective> stopped =
        new R()
            .usecaseFrom(
                "sample",
                "countdown",
                "basics",
                "システムは数を減らす",
                RawValues.of(Map.of("count", 13)),
                delegates)
            .orElseThrow()
            .interactedBy(actor);
    ResponseDirective directive = stopped.performedScenario().getLast().directive();
    assertThat(directive).isEqualTo(new ResponseDirective.responseWith(409));
    assertThat(log).containsExactly("足した処理", "足した処理", "足した処理");
  }
}
