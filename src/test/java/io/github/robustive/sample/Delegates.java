// 試験の見本（雛形が生成する想定の形を、手で書いたもの）。全部のユースケースの作り方を引数で受けて、DelegateMap を返す
package io.github.robustive.sample;

import io.github.robustive.DelegateMap;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.RelayUsecase.Relay;
import java.util.function.Supplier;

/** 振る舞いの置き場の組み立て。引数が足りないと、コンパイルが止まる（入れ忘れを、コンパイルで止める） */
public final class Delegates {

  private Delegates() {}

  /**
   * 全部のユースケースの、振る舞いの作り方を受けて、{@link DelegateMap} を返す。
   *
   * @param listConversations messaging.listConversations
   * @param countdown sample.countdown
   * @param relay sample.relay
   */
  public static DelegateMap of(
      Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations,
      Supplier<ScenarioDelegate<Countdown, ResponseDirective>> countdown,
      Supplier<ScenarioDelegate<Relay, ResponseDirective>> relay) {
    return DelegateMap.builder()
        .put(ListConversations.FACTORY, listConversations)
        .put(Countdown.FACTORY, countdown)
        .put(Relay.FACTORY, relay)
        .build();
  }
}
