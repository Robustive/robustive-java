// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package example.implementation.behaviors;

import example.domain.usecases.R;
import example.implementation.behaviors.messaging.ListConversationsBehavior;
import example.implementation.behaviors.messaging.ListConversationsDelegate;
import io.github.robustive.DelegateMap;
import java.util.Objects;

/**
 * ユースケースごとの依存から、振る舞いの表（実行の仕組みの {@code DelegateMap}）を組み立てる。robustive scaffold が作る
 * （手で直さない）。{@code BehaviorDelegates.of(deps).requireAll(R.FACTORIES)} で、入れ忘れを確かめられる
 */
public final class BehaviorDelegates {
  private BehaviorDelegates() {}

  /** ユースケースごとの、振る舞いに渡す依存（ドメインごとに入れ子） */
  public record Deps(Messaging messaging) {
    public Deps {
      Objects.requireNonNull(messaging, "messaging");
    }

    /** ドメイン messaging の、ユースケースごとの依存 */
    public record Messaging(ListConversationsBehavior.Deps listConversations) {
      public Messaging {
        Objects.requireNonNull(listConversations, "listConversations");
      }
    }
  }

  /** 振る舞いの表（ユースケースごとに、呼ばれるたびに、新しい振る舞いをつなぐクラスを作る） */
  public static DelegateMap of(Deps deps) {
    return DelegateMap.builder()
        .put(
            R.Messaging.ListConversations.FACTORY,
            () ->
                new ListConversationsDelegate(actor ->
                    new ListConversationsBehavior(deps.messaging().listConversations(), actor)))
        .build();
  }
}
