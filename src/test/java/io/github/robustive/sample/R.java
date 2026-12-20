// 試験の見本（生成物の形に揃えて、手で書いたもの）。型の入れ物。R.ドメイン.ユースケース.コース.シーン(値)
package io.github.robustive.sample;

import io.github.robustive.UsecaseFactoryMap;

/**
 * 試験の見本の {@code R}。インスタンスを作らない。ドメインは messaging と sample。ドメインごとの interface が、ユースケースごとの入れ物を
 * 継ぐ。{@code R.<ドメイン>.<ユースケース>.<コース>.<シーン>(値)} で、流す {@code Usecase} を作る（{@code new} を付けると、シーンの値）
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
