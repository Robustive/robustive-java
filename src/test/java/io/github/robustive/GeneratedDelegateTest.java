package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ConversationSummary;
import io.github.robustive.sample.ListConversationsBehavior;
import io.github.robustive.sample.ListConversationsDelegate;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

/**
 * 生成物の形の委譲（{@code <Usecase>Delegate}）は、手で書くクラスを、アクターが同じ（同じインスタンス）あいだ、1 つを使い回し、違えば
 * 作り直す。見本は messaging.listConversations（入口を 1 歩だけ進めてから、続きを流す）
 */
class GeneratedDelegateTest {

  private static final String ENTRY = "システムは参加している会話の一覧を取得する";
  private static final SampleActor.SignedIn ME = new SampleActor.SignedIn(new AccountId("a-1"));

  /** 手で書くクラスを作るたびに、作ったアクターを created に足す。一覧を引いた名義を asked に足す */
  private static ListConversationsDelegate delegate(List<Actor> created, List<AccountId> asked) {
    return new ListConversationsDelegate(actor -> {
      created.add(actor);
      return new ListConversationsBehavior(
          new ListConversationsBehavior.Deps(accountId -> {
            asked.add(accountId);
            return List.of(new ConversationSummary("conversation-1", "はじめての会話"));
          }),
          actor);
    });
  }

  private static Usecase<ListConversations, ResponseDirective> entry() {
    return ListConversations.FACTORY.usecaseFrom("basics", ENTRY, RawValues.empty());
  }

  @Test
  void 手で書くクラスは_アクターが同じあいだ_1つを使い回す() throws Exception {
    List<Actor> created = new CopyOnWriteArrayList<>();
    var delegate = delegate(created, new CopyOnWriteArrayList<>());

    var first = entry().set(delegate);
    first.progress(ME);
    first.interactedBy(ME);
    ListConversations.Basics.システムは参加している会話の一覧を取得する().set(delegate).interactedBy(ME);

    assertThat(created).hasSize(1).first().isSameAs(ME);
  }

  @Test
  void 続きを別のアクターで流すと_手で書くクラスを作り直し_そのアクターで動く() throws Exception {
    var otherMe = new SampleActor.SignedIn(new AccountId("a-2"));
    List<Actor> created = new CopyOnWriteArrayList<>();
    List<AccountId> asked = new CopyOnWriteArrayList<>();

    var usecase = entry().set(delegate(created, asked));
    usecase.progress(ME);
    var result = usecase.interactedBy(otherMe);

    assertThat(result).isInstanceOf(InteractResult.Success.class);
    assertThat(created).hasSize(2);
    assertThat(created.get(0)).isSameAs(ME);
    assertThat(created.get(1)).isSameAs(otherMe);
    // シーンの本体は、続きを流したアクターの名義で、一覧を引く
    assertThat(asked).containsExactly(otherMe.accountId());
  }

  @Test
  void 等しくても別のインスタンスのアクターなら_作り直す() throws Exception {
    var sameValue = new SampleActor.SignedIn(new AccountId("a-1"));
    List<Actor> created = new CopyOnWriteArrayList<>();

    var usecase = entry().set(delegate(created, new CopyOnWriteArrayList<>()));
    usecase.progress(ME);
    usecase.interactedBy(sameValue);

    assertThat(sameValue).isEqualTo(ME);
    assertThat(created).hasSize(2);
    assertThat(created.get(1)).isSameAs(sameValue);
  }
}
