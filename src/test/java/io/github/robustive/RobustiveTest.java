package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.R;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link Robustive}: 登録と、名前からの引き（入口） */
class RobustiveTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  private final R R = new R();

  private static ListConversationsBehavior listing() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
  }

  @Test
  void 名前から引いて_入口から流す() {
    var registration = R.scenarioFrom("messaging", "listConversations");

    assertThat(registration).isPresent();
    assertThat(registration.get().domain()).isEqualTo("messaging");
    assertThat(registration.get().usecase()).isEqualTo("listConversations");

    @SuppressWarnings("unchecked")
    var usecase =
        (Usecase<ListConversations, ResponseDirective>)
            registration.get().usecaseFrom("basics", ENTRY, RawValues.empty());
    var result = usecase.set(listing()).interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
  }

  @Test
  void 型を付けずに_名前から流せる() {
    InteractResult<?, ?> result =
        R.scenarioFrom("sample", "countdown")
            .orElseThrow()
            .usecaseFrom("basics", "知らない", RawValues.empty())
            .interactedBy(new SampleActor.SignedIn(ME));

    // 委譲が無い。入口は IllegalStateException
    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.BehaviorThrew.class);
  }

  @Test
  void 知らない入口は_シーンが無い() {
    @SuppressWarnings("unchecked")
    var usecase =
        (Usecase<ListConversations, ResponseDirective>)
            R.scenarioFrom("messaging", "listConversations")
                .orElseThrow()
                .usecaseFrom("basics", "知らない", RawValues.empty());

    var result = usecase.set(listing()).interactedBy(new SampleActor.SignedIn(ME));

    assertThat(((InteractResult.Failure<?, ?>) result).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 知らないドメインとユースケースは_空() {
    assertThat(R.scenarioFrom("知らない", "listConversations")).isEmpty();
    assertThat(R.scenarioFrom("messaging", "知らない")).isEmpty();
    assertThat(R.scenarioFrom("messaging", "countdown")).isEmpty();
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

    assertThat(robustive.scenarioFrom("a", "b")).isPresent();
    assertThat(robustive.scenarioFrom("c", "b")).isPresent();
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
    var registration = robustive.scenarioFrom("a", "b").orElseThrow();

    assertThatThrownBy(() -> registration.usecaseFrom("basics", "x", RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
  }
}
