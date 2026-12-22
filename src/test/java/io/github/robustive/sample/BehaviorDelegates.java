// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.DelegateMap;
import java.util.Objects;

/**
 * ユースケースごとの依存から、振る舞いの表（実行の仕組みの {@code DelegateMap}）を組み立てる。robustive scaffold が作る
 * （手で直さない）。{@code BehaviorDelegates.of(deps).requireAll(R.FACTORIES)} で、入れ忘れを確かめられる。
 *
 * <p>試験の見本の都合: sample.countdown と sample.relay は、試験の計器（{@link CountdownBehavior}、{@link RelayBehavior}。振る舞いを、
 * 委譲そのものとして 1 つで書いた）で、雛形の形の {@code <Usecase>Delegate}（手書きを {@code (Deps deps, Actor actor)} で作る）を
 * 持たないので、ここに載せない（雛形なら、載る）。そのため、ここで作った表は、{@code requireAll(R.FACTORIES)} で、sample.countdown と sample.relay だけが
 * 足りない。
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
