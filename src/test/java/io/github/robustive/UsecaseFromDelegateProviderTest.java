package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.CountdownBehavior;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsSkeleton;
import io.github.robustive.sample.R;
import io.github.robustive.sample.R.Requirements;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/**
 * {@link Robustive#usecaseFrom(String, String, String, String, RawValues, DelegateProvider)}: 名前から作った {@link
 * Usecase} に、{@link DelegateProvider} が作った委譲を渡す（Robustive-ts 1.3.0 の {@code delegateProvider}）。渡すのは、試験の中で
 * 手で書いた {@code DelegateProvider}（ラムダか、小さなクラス）。生成物の形の {@code R} の、型の付いた {@code usecaseFrom} は、{@code
 * RTypedUsecaseFromTest} で確かめる
 */
class UsecaseFromDelegateProviderTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  /** 振る舞いを登録していない、素の R */
  private final R R = new R();

  private static ListConversationsBehavior listing() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
  }

  /** 呼ばれた名前を書き留め、決まった委譲を返す */
  private static final class Recording implements DelegateProvider {
    final List<String> calls = new ArrayList<>();
    private final ScenarioDelegate<?, ?> delegate;

    Recording(ScenarioDelegate<?, ?> delegate) {
      this.delegate = delegate;
    }

    @Override
    public ScenarioDelegate<?, ?> delegateFor(String domain, String usecase) {
      calls.add(domain + "." + usecase);
      return delegate;
    }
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
  void 在る名前では_delegateForが_その名前で1回呼ばれ_返した委譲で最後まで流れる() {
    var provider = new Recording(listing());

    var usecase =
        R.usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), provider)
            .orElseThrow();

    assertThat(provider.calls).containsExactly("messaging.listConversations");
    assertReachedList(usecase.interactedBy(actor));
    assertThat(provider.calls).hasSize(1);
  }

  @Test
  void 無い名前では_空で_delegateForは呼ばれない() {
    var provider = new Recording(listing());

    assertThat(
            R.usecaseFrom(
                "知らない", "listConversations", "basics", ENTRY, RawValues.empty(), provider))
        .isEmpty();
    assertThat(R.usecaseFrom("messaging", "知らない", "basics", ENTRY, RawValues.empty(), provider))
        .isEmpty();
    assertThat(
            R.usecaseFrom("messaging", "countdown", "basics", ENTRY, RawValues.empty(), provider))
        .isEmpty();
    assertThat(R.usecaseFrom(null, null, "basics", ENTRY, RawValues.empty(), provider)).isEmpty();
    assertThat(provider.calls).isEmpty();
  }

  @Test
  void Scenarioがもとから持っていた委譲は_入れ替わる() {
    List<Scenario<ListConversations, ResponseDirective>> created = new ArrayList<>();
    var skeleton = new ListConversationsSkeleton();
    var holding =
        new R(
            Requirements.plain()
                .withMessaging(messaging ->
                    messaging.withListConversations((domain, usecase, id) -> {
                      var scenario =
                          new Scenario<ListConversations, ResponseDirective>(domain, usecase, id);
                      scenario.setDelegate(skeleton);
                      created.add(scenario);
                      return scenario;
                    })));
    var provided = listing();

    var result =
        holding
            .usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                new Recording(provided))
            .orElseThrow()
            .interactedBy(actor);

    assertThat(created).hasSize(1);
    assertThat(created.getFirst().delegate()).isSameAs(provided);
    assertReachedList(result);
  }

  @Test
  void delegateProviderがnullなら_名前に関わらず_NullPointerException() {
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                (DelegateProvider) null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("delegateProvider");
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "知らない", "知らない", "basics", ENTRY, RawValues.empty(), (DelegateProvider) null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("delegateProvider");
  }

  @Test
  void delegateForがnullを返すと_NullPointerException() {
    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                (domain, usecase) -> null))
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("messaging.listConversations");
  }

  @Test
  void delegateForが投げた例外は_そのまま出る() {
    var thrown = new IllegalStateException("作れない");

    assertThatThrownBy(() ->
            R.usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                (domain, usecase) -> {
                  throw thrown;
                }))
        .isSameAs(thrown);
  }

  @Test
  void 型の合わない委譲で_入口の名前を知らなければ_NoSuchSceneの失敗() {
    var countdown = new CountdownBehavior();

    var result =
        R.usecaseFrom(
                "messaging",
                "listConversations",
                "basics",
                ENTRY,
                RawValues.empty(),
                new Recording(countdown))
            .orElseThrow()
            .interactedBy(actor);

    assertThat(result).isInstanceOf(InteractResult.Failure.class);
    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(result.performedScenario()).isEmpty();
    assertThat(countdown.calls()).isEqualTo(1);
  }

  @Test
  @SuppressWarnings("unchecked")
  void 型の合わない委譲で_入口の名前を知っていれば_その委譲のシーンで最後まで流れ_読んだ所でClassCastException() {
    // sample.countdown に、messaging.listConversations の振る舞いを渡す。入口の名前は、渡した振る舞いのもの
    var usecase =
        (Usecase<Countdown, ResponseDirective>)
            R.usecaseFrom(
                    "sample",
                    "countdown",
                    "basics",
                    ENTRY,
                    RawValues.empty(),
                    new Recording(listing()))
                .orElseThrow();

    InteractResult<Countdown, ResponseDirective> result = usecase.interactedBy(actor);

    assertReachedList(result);
    assertThat(result.domain()).isEqualTo("sample");
    assertThat(result.usecase()).isEqualTo("countdown");
    var success = (InteractResult.Success<Countdown, ResponseDirective>) result;
    assertThatThrownBy(
            () -> {
              Countdown scene = success.lastSceneContext().scene();
              assertThat(scene).isNotNull();
            })
        .isInstanceOf(ClassCastException.class);
  }

  @Test
  void withIdの写しは_この口で渡した委譲を引き継ぐ() {
    var provider = new Recording(listing());
    var usecase =
        R.usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), provider)
            .orElseThrow();

    var copy = usecase.withId("fixed-id");

    assertThat(copy.id()).isEqualTo("fixed-id");
    var result = copy.interactedBy(actor);
    assertReachedList(result);
    assertThat(result.id()).isEqualTo("fixed-id");
    assertThat(provider.calls).hasSize(1);
  }

  /** 名前で振り分ける、手で書いた DelegateProvider（ユースケースごとに、作った回数を数える） */
  private static final class ByName implements DelegateProvider {
    final AtomicInteger listingCalls = new AtomicInteger();
    final AtomicInteger countdownCalls = new AtomicInteger();

    @Override
    public ScenarioDelegate<?, ?> delegateFor(String domain, String usecase) {
      return switch (domain + "." + usecase) {
        case "messaging.listConversations" -> {
          listingCalls.incrementAndGet();
          yield listing();
        }
        case "sample.countdown" -> {
          countdownCalls.incrementAndGet();
          yield new CountdownBehavior();
        }
        default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
      };
    }
  }

  @Test
  void 名前で振り分けるproviderは_名前が見つかったユースケースの分だけを_1回作る() {
    var provider = new ByName();

    var listed =
        R.usecaseFrom(
                "messaging", "listConversations", "basics", ENTRY, RawValues.empty(), provider)
            .orElseThrow()
            .interactedBy(actor);
    assertReachedList(listed);
    assertThat(provider.listingCalls).hasValue(1);
    assertThat(provider.countdownCalls).hasValue(0);

    var counted =
        R.usecaseFrom(
                "sample",
                "countdown",
                "basics",
                "システムは数を減らす",
                RawValues.of(Map.of("count", 2)),
                provider)
            .orElseThrow()
            .interactedBy(actor);
    assertThat(counted).isInstanceOf(InteractResult.Success.class);
    assertThat(counted.performedScenario().getLast().scene())
        .isEqualTo(new Countdown.システムは数え終わったことを伝える());
    assertThat(provider.listingCalls).hasValue(1);
    assertThat(provider.countdownCalls).hasValue(1);

    // 登録に無い名前では、provider を呼ばない（呼べば、IllegalStateException）
    assertThat(R.usecaseFrom("知らない", "知らない", "basics", ENTRY, RawValues.empty(), provider))
        .isEmpty();
    assertThat(provider.listingCalls).hasValue(1);
    assertThat(provider.countdownCalls).hasValue(1);
  }
}
