package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.R;
import io.github.robustive.sample.R.Requirements;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** {@link Robustive}: 登録と、名前からの引き（入口） */
class RobustiveTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final R R = new R();

  /** 振る舞いを、登録した作り方（{@link ScenarioFactory}）が作る {@link Scenario} に持たせた R（名前から流す形） */
  private final R holding =
      new R(
          Requirements.plain()
              .withMessaging(messaging ->
                  messaging.withListConversations((domain, usecase, id) -> {
                    var scenario =
                        new Scenario<ListConversations, ResponseDirective>(domain, usecase, id);
                    scenario.setDelegate(listing());
                    return scenario;
                  })));

  private static ListConversationsBehavior listing() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
  }

  @Test
  void 名前から_入口から流す() {
    Optional<Usecase<?, ?>> usecase =
        holding.usecaseFrom("messaging", "listConversations", "basics", ENTRY, RawValues.empty());

    assertThat(usecase).isPresent();
    InteractResult<?, ?> result = usecase.get().interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario())
        .extracting(context -> (Object) context.scene())
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
  }

  @Test
  void 名前から作ったUsecaseは_名前と入口を持つ() {
    var usecase =
        R.usecaseFrom("messaging", "listConversations", "basics", ENTRY, RawValues.empty())
            .orElseThrow();

    assertThat(usecase.domain()).isEqualTo("messaging");
    assertThat(usecase.name()).isEqualTo("listConversations");
    assertThat(usecase.course()).isEqualTo("basics");
    assertThat(usecase.scene()).isEqualTo(ENTRY);
    assertThat(usecase.startsFromEntry()).isTrue();
  }

  @Test
  void 呼ぶたびに_別のUsecase_別のidと別のScenario() {
    List<Scenario<?, ?>> created = new ArrayList<>();
    var robustive =
        new R(
            Requirements.plain()
                .withMessaging(messaging ->
                    messaging.withListConversations((domain, usecase, id) -> {
                      var scenario =
                          new Scenario<ListConversations, ResponseDirective>(domain, usecase, id);
                      created.add(scenario);
                      return scenario;
                    })));

    var first =
        robustive
            .usecaseFrom("messaging", "listConversations", "basics", ENTRY, RawValues.empty())
            .orElseThrow();
    var second =
        robustive
            .usecaseFrom("messaging", "listConversations", "basics", ENTRY, RawValues.empty())
            .orElseThrow();

    assertThat(first).isNotSameAs(second);
    assertThat(first.id()).isNotEqualTo(second.id());
    assertThat(created).hasSize(2);
    assertThat(created.get(0)).isNotSameAs(created.get(1));
    assertThat(created).extracting(Scenario::id).containsExactly(first.id(), second.id());
  }

  @Test
  void 型を付けずに_名前から流せる() {
    InteractResult<?, ?> result =
        R.usecaseFrom("sample", "countdown", "basics", "知らない", RawValues.empty())
            .orElseThrow()
            .interactedBy(new SampleActor.SignedIn(ME));

    // 委譲が無い。入口は IllegalStateException
    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.BehaviorThrew.class);
  }

  @Test
  void 知らない入口でも_Usecaseは返り_流すとシーンが無い() {
    var usecase =
        holding.usecaseFrom("messaging", "listConversations", "basics", "知らない", RawValues.empty());

    assertThat(usecase).isPresent();
    assertThat(usecase.get().scene()).isEqualTo("知らない");
    var result = usecase.get().interactedBy(new SampleActor.SignedIn(ME));

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
    assertThat(result.performedScenario()).isEmpty();
  }

  @Test
  void 知らないコースでも_Usecaseは返り_流すとシーンが無い() {
    var result =
        holding
            .usecaseFrom("messaging", "listConversations", "知らない", ENTRY, RawValues.empty())
            .orElseThrow()
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 知らないドメインとユースケースは_空() {
    assertThat(R.usecaseFrom("知らない", "listConversations", "basics", ENTRY, RawValues.empty()))
        .isEmpty();
    assertThat(R.usecaseFrom("messaging", "知らない", "basics", ENTRY, RawValues.empty())).isEmpty();
    assertThat(R.usecaseFrom("messaging", "countdown", "basics", ENTRY, RawValues.empty()))
        .isEmpty();
    assertThat(R.usecaseFrom("", "", "basics", ENTRY, RawValues.empty())).isEmpty();
    assertThat(R.usecaseFrom(null, null, "basics", ENTRY, RawValues.empty())).isEmpty();
  }

  @Test
  void 在る名前で_コースとシーンと生の値がnullなら_NullPointerException() {
    assertThatThrownBy(
            () -> R.usecaseFrom("messaging", "listConversations", null, ENTRY, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() ->
            R.usecaseFrom("messaging", "listConversations", "basics", null, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> R.usecaseFrom("messaging", "listConversations", "basics", ENTRY, null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void 名前の一覧() {
    assertThat(R.domains()).containsExactly("messaging", "sample");
    assertThat(R.usecasesOf("messaging")).containsExactly("listConversations");
    assertThat(R.usecasesOf("sample")).containsExactly("countdown");
    assertThat(R.usecasesOf("知らない")).isEmpty();
    assertThatThrownBy(() -> R.domains().add("x"))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void 同じ名前を2回登録すると_IllegalStateException() {
    assertThatThrownBy(() ->
            new Robustive() {
              {
                register("a", "b", Scenario::new);
                register("a", "b", Scenario::new);
              }
            })
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("a.b");
  }

  @Test
  void ドメインが違えば_同じユースケースの名前を登録できる() {
    var robustive =
        new Robustive() {
          {
            register("a", "b", Scenario::new);
            register("c", "b", Scenario::new);
          }
        };

    var ab = robustive.usecaseFrom("a", "b", "basics", "x", RawValues.empty()).orElseThrow();
    var cb = robustive.usecaseFrom("c", "b", "basics", "x", RawValues.empty()).orElseThrow();
    assertThat(ab.domain()).isEqualTo("a");
    assertThat(cb.domain()).isEqualTo("c");
    assertThat(cb.name()).isEqualTo("b");
  }

  @Test
  void 空の名前は_登録できない() {
    assertThatThrownBy(() ->
            new Robustive() {
              {
                register("", "b", Scenario::new);
              }
            })
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new Robustive() {
              {
                register("a", "", Scenario::new);
              }
            })
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 作り方がnullを返すと_作るときにNullPointerException() {
    var robustive =
        new Robustive() {
          {
            register("a", "b", (domain, usecase, id) -> null);
          }
        };

    assertThatThrownBy(() -> robustive.usecaseFrom("a", "b", "basics", "x", RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
  }
}
