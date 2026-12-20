// 試験の見本（生成物の形に揃えて、手で書いたもの）。basics から流れる、回る、指示で止まる、を試す
package io.github.robustive.sample;

import io.github.robustive.Scenes;

/** usecase: 数を数える（試験だけの見本） */
public sealed interface Countdown extends Scenes {

  sealed interface Basics extends Countdown, Scenes.Basic {}

  sealed interface Alternatives extends Countdown, Scenes.Alternative {}

  sealed interface Goals extends Countdown, Scenes.Goal {}

  record システムは数を減らす(long count) implements Basics {}

  record 不吉な数の場合_システムは数えるのをやめる(long count) implements Alternatives {}

  record システムは数え終わったことを伝える() implements Goals {}
}
