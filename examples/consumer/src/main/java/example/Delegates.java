// 利用側の見本（雛形が生成する想定の形を、手で書いたもの。名前と置き場は、robustive-harness-ts が決める）
package example;

import example.messaging.ListConversationsUsecase.ListConversations;
import example.messaging.ResponseDirective;
import io.github.robustive.DelegateMap;
import io.github.robustive.ScenarioDelegate;
import java.util.function.Supplier;

/**
 * 振る舞いの置き場の組み立て（本番の組み立て）。全部のユースケースの作り方を引数で受けて、{@link DelegateMap} を返す。ユースケースが増えると、
 * 引数が増えるので、入れ忘れはコンパイルで止まる。試験や、一部だけ入れるときは、{@link DelegateMap#builder()} を直に使う
 */
public final class Delegates {

  private Delegates() {}

  /**
   * 全部のユースケースの、振る舞いの作り方を受ける。
   *
   * @param listConversations messaging.listConversations
   */
  public static DelegateMap of(
      Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations) {
    return DelegateMap.builder().put(ListConversations.FACTORY, listConversations).build();
  }
}
