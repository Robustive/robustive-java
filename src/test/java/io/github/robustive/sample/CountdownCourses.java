// 試験の見本（生成物の形に揃えて、手で書いたもの）。ユースケースごとの、コースとシーンの選び口
package io.github.robustive.sample;

import io.github.robustive.Robustive;
import io.github.robustive.Usecase;

/** sample.countdown のコース。{@code R.sample.countdown.basics.シーン(値)} */
public final class CountdownCourses {

  private final Robustive.UsecaseFactory<Countdown, ResponseDirective> usecaseFactory;

  public final Basics basics = new Basics();
  public final Alternatives alternatives = new Alternatives();
  public final Goals goals = new Goals();

  public CountdownCourses(Robustive.UsecaseFactory<Countdown, ResponseDirective> usecaseFactory) {
    this.usecaseFactory = usecaseFactory;
  }

  /** basics のシーン */
  public final class Basics {
    private Basics() {}

    public Usecase<Countdown, ResponseDirective> システムは数を減らす(long count) {
      return usecaseFactory.startingWith(new Countdown.システムは数を減らす(count));
    }
  }

  /** alternatives のシーン */
  public final class Alternatives {
    private Alternatives() {}

    public Usecase<Countdown, ResponseDirective> 不吉な数の場合_システムは数えるのをやめる(long count) {
      return usecaseFactory.startingWith(new Countdown.不吉な数の場合_システムは数えるのをやめる(count));
    }
  }

  /** goals のシーン */
  public final class Goals {
    private Goals() {}

    public Usecase<Countdown, ResponseDirective> システムは数え終わったことを伝える() {
      return usecaseFactory.startingWith(new Countdown.システムは数え終わったことを伝える());
    }
  }
}
