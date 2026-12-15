package example;

import static org.assertj.core.api.Assertions.assertThat;

import example.messaging.AccountId;
import example.messaging.ConversationSummary;
import example.messaging.ListConversations;
import example.messaging.ListConversationsBehavior;
import example.messaging.ListConversationsSkeleton;
import example.messaging.ResponseDirective;
import example.messaging.SampleActor;
import io.github.robustive.Context;
import io.github.robustive.Course;
import io.github.robustive.FailureReason;
import io.github.robustive.RawValues;
import io.github.robustive.Result;
import io.github.robustive.Start;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 利用側から、ライブラリを依存として読み、雛形の形のコードで、シナリオを流す */
class ConsumerScenarioTest {

  private static final AccountId ME = new AccountId("account-1");
  private static final List<ConversationSummary> MINE =
      List.of(new ConversationSummary("conversation-1", "はじめての会話"));
  private static final String ENTRY = "システムは参加している会話の一覧を取得する";

  private final SampleActor.SignedIn actor = new SampleActor.SignedIn(ME);

  @Test
  void 書いてある振る舞いで_ゴールまで流れる() {
    var behavior =
        new ListConversationsBehavior(actor, new ListConversationsBehavior.Deps(accountId -> MINE));

    Result<ListConversations, ResponseDirective> result =
        behavior.interactedBy(actor, Start.fromEntry("basics", ENTRY, RawValues.empty()));

    assertThat(result).isInstanceOf(Result.Success.class);
    var success = (Result.Success<ListConversations, ResponseDirective>) result;
    assertThat(success.performed())
        .extracting(Context::scene)
        .containsExactly(
            new ListConversations.システムは参加している会話の一覧を取得する(ME),
            new ListConversations.システムは会話の一覧を表示する(MINE));
    assertThat(success.last()).isEqualTo(Context.just(new ListConversations.システムは会話の一覧を表示する(MINE)));
    assertThat(success.last().course()).isEqualTo(Course.goals);
  }

  @Test
  void 骨組みのままだと_NotImplementedYetで止まる() {
    var skeleton = new ListConversationsSkeleton(actor);
    Result<ListConversations, ResponseDirective> result =
        skeleton.interactedBy(actor, Start.fromEntry("basics", ENTRY, RawValues.empty()));

    assertThat(result).isInstanceOf(Result.Failure.class);
    var reason = ((Result.Failure<ListConversations, ResponseDirective>) result).reason();
    assertThat(reason).isInstanceOf(FailureReason.NotImplementedYet.class);
    var error = ((FailureReason.NotImplementedYet) reason).error();
    var where = "messaging.listConversations.endpoints.basics." + ENTRY;
    assertThat(error.where()).isEqualTo(where);
    assertThat(error.getMessage()).startsWith("NotImplementedYet: ").contains(where);
    assertThat(result.performed()).isEmpty();
  }

  @Test
  void id_と完了の受け口を渡して流すと_受け口が1回呼ばれる() {
    var behavior =
        new ListConversationsBehavior(actor, new ListConversationsBehavior.Deps(accountId -> MINE));
    List<Result<?, ?>> completed = new ArrayList<>();

    Result<ListConversations, ResponseDirective> result =
        behavior.interactedBy(
            actor,
            Start.fromEntry("basics", ENTRY, RawValues.empty()),
            "consumer-3",
            completed::add);

    assertThat(result).isInstanceOf(Result.Success.class);
    assertThat(result.id()).isEqualTo("consumer-3");
    assertThat(completed).hasSize(1);
    assertThat(completed.getFirst()).isSameAs(result);
  }

  @Test
  void 見本の入口は_同じ結果を返す() {
    var written =
        Main.run(
            actor,
            new ListConversationsBehavior(actor, new ListConversationsBehavior.Deps(a -> MINE)));
    var skeleton = Main.run(actor, new ListConversationsSkeleton(actor));

    assertThat(written).isInstanceOf(Result.Success.class);
    assertThat(((Result.Failure<?, ?>) skeleton).reason())
        .isInstanceOf(FailureReason.NotImplementedYet.class);
  }
}
