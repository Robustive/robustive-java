// 試験の見本（生成物の形に揃えて、手で書いたもの）。コースをまたいで、同じ名前のシーンを置く（D-37）
package io.github.robustive.sample;

import io.github.robustive.Scenes;
import io.github.robustive.Usecase;
import io.github.robustive.UsecaseFactory;

/** sample.relay の入れ物。{@code R.Sample} が継ぐ */
public interface RelayUsecase {

  /**
   * usecase: 値を確かめて返す（試験だけの見本）。basics と alternatives に、同じ名前のシーン「システムは値を確かめる」がある。basics で負の数を
   * 受けると、符号を変えて、alternatives の同じ名前のシーンへ進む
   */
  sealed interface Relay extends Scenes {

    /** 名前と、権限の関数を束ねた定数 */
    UsecaseFactory<Relay, ResponseDirective> FACTORY =
        UsecaseFactory.of("sample", "relay", new SampleAuthorizer());

    sealed interface Basics extends Relay, Scenes.Basic {
      record システムは値を確かめる(long value) implements Basics {}

      static Usecase<Relay, ResponseDirective> システムは値を確かめる(long value) {
        return FACTORY.create(new システムは値を確かめる(value));
      }
    }

    sealed interface Alternatives extends Relay, Scenes.Alternative {
      /** basics と同じ名前。直した値を確かめる */
      record システムは値を確かめる(long value) implements Alternatives {}

      static Usecase<Relay, ResponseDirective> システムは値を確かめる(long value) {
        return FACTORY.create(new システムは値を確かめる(value));
      }
    }

    sealed interface Goals extends Relay, Scenes.Goal {
      record システムは値を返す(long value) implements Goals {}

      record システムは直した値を返す(long value) implements Goals {}

      static Usecase<Relay, ResponseDirective> システムは値を返す(long value) {
        return FACTORY.create(new システムは値を返す(value));
      }

      static Usecase<Relay, ResponseDirective> システムは直した値を返す(long value) {
        return FACTORY.create(new システムは直した値を返す(value));
      }
    }
  }
}
