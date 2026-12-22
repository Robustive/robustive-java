// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.Scenes;
import io.github.robustive.Usecase;
import io.github.robustive.UsecaseFactory;

/** sample.countdown の入れ物（シーンの型と {@code FACTORY}）。{@code R} のドメインの interface が継ぐ */
public interface CountdownUsecase {

  /** usecase: 数を数える（試験だけの見本。basics から流れる、回る、指示で止まる、を試す） */
  sealed interface Countdown extends Scenes {

    /** 名前と、始めてよいかを確かめる関数（定義の static authorizations） */
    UsecaseFactory<Countdown, ResponseDirective> FACTORY =
        UsecaseFactory.of("sample", "countdown", CountdownAuthorizer::canAuthorize);

    /** basics のシーン */
    sealed interface Basics extends Countdown, Scenes.Basic {
      record システムは数を減らす(long count) implements Basics {}

      static Usecase<Countdown, ResponseDirective> システムは数を減らす(long count) {
        return FACTORY.create(new システムは数を減らす(count));
      }
    }

    /** alternatives のシーン */
    sealed interface Alternatives extends Countdown, Scenes.Alternative {
      record 不吉な数の場合_システムは数えるのをやめる(long count) implements Alternatives {}

      static Usecase<Countdown, ResponseDirective> 不吉な数の場合_システムは数えるのをやめる(long count) {
        return FACTORY.create(new 不吉な数の場合_システムは数えるのをやめる(count));
      }
    }

    /** goals のシーン */
    sealed interface Goals extends Countdown, Scenes.Goal {
      record システムは数え終わったことを伝える() implements Goals {}

      static Usecase<Countdown, ResponseDirective> システムは数え終わったことを伝える() {
        return FACTORY.create(new システムは数え終わったことを伝える());
      }
    }
  }
}
