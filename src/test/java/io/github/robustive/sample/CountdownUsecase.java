// 試験の見本（生成物の形に揃えて、手で書いたもの）。basics から流れる、回る、指示で止まる、を試す
package io.github.robustive.sample;

import io.github.robustive.Scenes;
import io.github.robustive.Usecase;
import io.github.robustive.UsecaseFactory;

/** sample.countdown の入れ物。{@code R.Sample} が継ぐ */
public interface CountdownUsecase {

  /** usecase: 数を数える（試験だけの見本） */
  sealed interface Countdown extends Scenes {

    /** 名前と、権限の関数を束ねた定数 */
    UsecaseFactory<Countdown, ResponseDirective> FACTORY =
        UsecaseFactory.of("sample", "countdown", new SampleAuthorizer());

    sealed interface Basics extends Countdown, Scenes.Basic {
      record システムは数を減らす(long count) implements Basics {}

      static Usecase<Countdown, ResponseDirective> システムは数を減らす(long count) {
        return FACTORY.create(new システムは数を減らす(count));
      }
    }

    sealed interface Alternatives extends Countdown, Scenes.Alternative {
      record 不吉な数の場合_システムは数えるのをやめる(long count) implements Alternatives {}

      static Usecase<Countdown, ResponseDirective> 不吉な数の場合_システムは数えるのをやめる(long count) {
        return FACTORY.create(new 不吉な数の場合_システムは数えるのをやめる(count));
      }
    }

    sealed interface Goals extends Countdown, Scenes.Goal {
      record システムは数え終わったことを伝える() implements Goals {}

      static Usecase<Countdown, ResponseDirective> システムは数え終わったことを伝える() {
        return FACTORY.create(new システムは数え終わったことを伝える());
      }
    }
  }
}
