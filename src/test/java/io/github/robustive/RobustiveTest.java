package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.Countdown;
import io.github.robustive.sample.ListConversations;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.R;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * {@link Robustive}: 登録と、名前の一覧と、登録の結果（{@link Robustive.UsecaseFactory}）から入口で作ること。名前（文字）から引くのは、生成物の形の
 * {@code R} の {@code usecaseFrom}（{@code RTypedUsecaseFromTest}）
 */
class RobustiveTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));

  /** だれでも通す */
  private static final Authorizer ANYONE = (actor, course, sceneName) -> true;

  private final R R = new R();

  private static ListConversationsBehavior listing() {
    return new ListConversationsBehavior(new ListConversationsBehavior.Deps(a -> MINE));
  }

  @Test
  void 登録した作り方が委譲を持たせれば_setせずに_入口から流れる() {
    var holding =
        new Robustive() {
          final UsecaseFactory<ListConversations, ResponseDirective> listConversations =
              register(
                  "messaging",
                  "listConversations",
                  (domain, usecase, id) -> {
                    var scenario =
                        new Scenario<ListConversations, ResponseDirective>(domain, usecase, id);
                    scenario.setDelegate(listing());
                    return scenario;
                  },
                  ANYONE);
        };

    InteractResult<ListConversations, ResponseDirective> result =
        holding
            .listConversations
            .usecaseFrom("basics", ENTRY, RawValues.empty())
            .interactedBy(new SampleActor.SignedIn(ME));

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
  }

  @Test
  void 入口から作るたびに_別のUsecase_別のidと別のScenario() {
    List<Scenario<?, ?>> created = new ArrayList<>();
    var robustive =
        new Robustive() {
          final UsecaseFactory<ListConversations, ResponseDirective> listConversations =
              register(
                  "messaging",
                  "listConversations",
                  (domain, usecase, id) -> {
                    var scenario =
                        new Scenario<ListConversations, ResponseDirective>(domain, usecase, id);
                    created.add(scenario);
                    return scenario;
                  },
                  ANYONE);
        };

    var first = robustive.listConversations.usecaseFrom("basics", ENTRY, RawValues.empty());
    var second = robustive.listConversations.usecaseFrom("basics", ENTRY, RawValues.empty());

    assertThat(first).isNotSameAs(second);
    assertThat(first.id()).isNotEqualTo(second.id());
    assertThat(created).hasSize(2);
    assertThat(created.get(0)).isNotSameAs(created.get(1));
    assertThat(created).extracting(Scenario::id).containsExactly(first.id(), second.id());
  }

  @Test
  void 入口から作るとき_コースとシーンと生の値がnullなら_NullPointerException() {
    var robustive =
        new Robustive() {
          final UsecaseFactory<ListConversations, ResponseDirective> listConversations =
              register("messaging", "listConversations", Scenario::new, ANYONE);
        };
    var factory = robustive.listConversations;

    assertThatThrownBy(() -> factory.usecaseFrom(null, ENTRY, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> factory.usecaseFrom("basics", null, RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> factory.usecaseFrom("basics", ENTRY, null))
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
                register("a", "b", Scenario::new, ANYONE);
                register("a", "b", Scenario::new, ANYONE);
              }
            })
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("a.b");
  }

  @Test
  void ドメインが違えば_同じユースケースの名前を登録できる() {
    var robustive =
        new Robustive() {
          final UsecaseFactory<Countdown, ResponseDirective> ab =
              register("a", "b", Scenario::new, ANYONE);
          final UsecaseFactory<Countdown, ResponseDirective> cb =
              register("c", "b", Scenario::new, ANYONE);
        };

    var ab = robustive.ab.usecaseFrom("basics", "x", RawValues.empty());
    var cb = robustive.cb.usecaseFrom("basics", "x", RawValues.empty());
    assertThat(ab.domain()).isEqualTo("a");
    assertThat(cb.domain()).isEqualTo("c");
    assertThat(cb.name()).isEqualTo("b");
    assertThat(robustive.domains()).containsExactly("a", "c");
    assertThat(robustive.usecasesOf("a")).containsExactly("b");
    assertThat(robustive.usecasesOf("c")).containsExactly("b");
  }

  @Test
  void 空の名前は_登録できない() {
    assertThatThrownBy(() ->
            new Robustive() {
              {
                register("", "b", Scenario::new, ANYONE);
              }
            })
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new Robustive() {
              {
                register("a", "", Scenario::new, ANYONE);
              }
            })
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void 確かめる関数がnullなら_登録できない() {
    assertThatThrownBy(() ->
            new Robustive() {
              {
                register("a", "b", Scenario::new, null);
              }
            })
        .isInstanceOf(NullPointerException.class)
        .hasMessageContaining("authorizer");
  }

  @Test
  void 作り方がnullを返すと_作るときにNullPointerException() {
    var robustive =
        new Robustive() {
          final UsecaseFactory<Countdown, ResponseDirective> ab =
              register("a", "b", (domain, usecase, id) -> null, ANYONE);
        };

    assertThatThrownBy(() -> robustive.ab.usecaseFrom("basics", "x", RawValues.empty()))
        .isInstanceOf(NullPointerException.class);
  }
}
