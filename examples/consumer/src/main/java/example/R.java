// 利用側の見本（生成物の形に揃えて、手で書いたもの）。型の入れ物。R.ドメイン.ユースケース.コース.シーン(値)
package example;

import example.messaging.ListConversationsUsecase;
import example.messaging.ResponseDirective;
import io.github.robustive.UsecaseFactoryMap;

/**
 * 利用側の見本の {@code R}。インスタンスを作らない。ドメインは messaging。ドメインごとの interface が、ユースケースごとの入れ物を継ぐ。{@code
 * R.<ドメイン>.<ユースケース>.<コース>.<シーン>(値)} で、流す {@code Usecase} を作る（{@code new} を付けると、シーンの値）。外から来た
 * 名前で引くときは {@link #FACTORIES}
 */
public final class R {

  private R() {}

  /** ドメイン messaging */
  public interface Messaging extends ListConversationsUsecase {}

  /** {@code FACTORY} の一覧（外から来た名前で引く。名前が重なれば、読み込むときに投げる） */
  public static final UsecaseFactoryMap<ResponseDirective> FACTORIES =
      UsecaseFactoryMap.of(Messaging.ListConversations.FACTORY);
}
