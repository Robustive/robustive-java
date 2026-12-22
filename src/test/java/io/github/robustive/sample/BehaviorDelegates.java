// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.DelegateMap;
import java.util.Objects;

/**
 * ユースケースごとの依存から、振る舞いの表（実行の仕組みの {@code DelegateMap}）を組み立てる。robustive scaffold が作る
 * （手で直さない）。{@code BehaviorDelegates.of(deps).requireAll(R.FACTORIES)} で、入れ忘れを確かめられる。
 *
 * <p>試験の見本の都合: sample.countdown は、試験の計器（{@link CountdownBehavior}。振る舞いを、委譲そのものとして 1 つで書いた）で、
 * 雛形の形の {@code CountdownDelegate} と {@code CountdownBehavior.Deps} を持たないので、ここに載せない（雛形なら、載る）。
 * そのため、ここで作った表は、{@code requireAll(R.FACTORIES)} で、sample.countdown だけが足りない。
 */
public final class BehaviorDelegates {
  private BehaviorDelegates() {}

  /** ユースケースごとの、振る舞いに渡す依存（ドメインごとに入れ子） */
  public record Deps(Messaging messaging, Sample sample) {
    public Deps {
      Objects.requireNonNull(messaging, "messaging");
      Objects.requireNonNull(sample, "sample");
    }

    /** ドメイン messaging の、ユースケースごとの依存 */
    public record Messaging(ListConversationsBehavior.Deps listConversations) {
      public Messaging {
        Objects.requireNonNull(listConversations, "listConversations");
      }
    }

    /** ドメイン sample の、ユースケースごとの依存（sample.countdown は、載せない。クラスの説明） */
    public record Sample(RelayBehavior.Deps relay) {
      public Sample {
        Objects.requireNonNull(relay, "relay");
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
        .put(
            R.Sample.Relay.FACTORY,
            () -> new RelayDelegate(actor -> new RelayBehavior(deps.sample().relay(), actor)))
        .build();
  }
}
