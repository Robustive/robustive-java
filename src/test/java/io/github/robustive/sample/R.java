// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.UsecaseFactoryMap;

/**
 * ユースケースの名前の入れ物（インスタンスを作らない）。{@code R.<ドメイン>.<ユースケース>.<コース>.<シーン>(値)} で、
 * 流せる {@code Usecase} を作る（{@code new} を付けると、シーンの値）。外から来た名前で引くときは {@link #FACTORIES}。
 * 載せるのは、言語をまたぐユースケース（定義の順）。
 */
public final class R {
  private R() {}

  /** ドメイン messaging */
  public interface Messaging extends ListConversationsUsecase {}

  /** ドメイン sample */
  public interface Sample extends CountdownUsecase, RelayUsecase {}

  /** {@code FACTORY} の一覧（外から来た名前で引く） */
  public static final UsecaseFactoryMap<ResponseDirective> FACTORIES =
      UsecaseFactoryMap.of(
          Messaging.ListConversations.FACTORY, Sample.Countdown.FACTORY, Sample.Relay.FACTORY);
}
