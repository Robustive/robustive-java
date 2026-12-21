// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.Scenes;
import io.github.robustive.Usecase;
import io.github.robustive.UsecaseFactory;

/** sample.relay の入れ物（シーンの型と {@code FACTORY}）。{@code R} のドメインの interface が継ぐ */
public interface RelayUsecase {

  /**
   * usecase: 値を確かめて返す（試験だけの見本。basics と alternatives に、同じ名前のシーン「システムは値を確かめる」がある（D-37）。
   * basics で負の数を受けると、符号を変えて、alternatives の同じ名前のシーンへ進む）
   */
  sealed interface Relay extends Scenes {

    /** 名前と、始めてよいかを確かめる関数（定義の static authorizations） */
    UsecaseFactory<Relay, ResponseDirective> FACTORY =
        UsecaseFactory.of("sample", "relay", RelayAuthorizer::canAuthorize);

    /** basics のシーン */
    sealed interface Basics extends Relay, Scenes.Basic {
      record システムは値を確かめる(long value) implements Basics {}

      static Usecase<Relay, ResponseDirective> システムは値を確かめる(long value) {
        return FACTORY.create(new システムは値を確かめる(value));
      }
    }

    /** alternatives のシーン */
    sealed interface Alternatives extends Relay, Scenes.Alternative {
      /** basics と同じ名前。直した値を確かめる */
      record システムは値を確かめる(long value) implements Alternatives {}

      static Usecase<Relay, ResponseDirective> システムは値を確かめる(long value) {
        return FACTORY.create(new システムは値を確かめる(value));
      }
    }

    /** goals のシーン */
    sealed interface Goals extends Relay, Scenes.Goal {
      record システムは値を返す(long value) implements Goals {}

      record システムは直した値を返す(long value) implements Goals {}

      /** 来た値が整数でない（入口が返す、形の悪いときのゴール） */
      record 値が整数でない場合_システムは値の誤りを伝える() implements Goals {}

      static Usecase<Relay, ResponseDirective> システムは値を返す(long value) {
        return FACTORY.create(new システムは値を返す(value));
      }

      static Usecase<Relay, ResponseDirective> システムは直した値を返す(long value) {
        return FACTORY.create(new システムは直した値を返す(value));
      }

      static Usecase<Relay, ResponseDirective> 値が整数でない場合_システムは値の誤りを伝える() {
        return FACTORY.create(new 値が整数でない場合_システムは値の誤りを伝える());
      }
    }
  }
}
