// 試験の見本（生成物の形に揃えて、手で書いたもの）。補完の効く R.ドメイン.ユースケース.コース.シーン(値)
package io.github.robustive.sample;

import io.github.robustive.Robustive;
import io.github.robustive.Scenario;
import io.github.robustive.ScenarioFactory;
import java.time.InstantSource;
import java.util.Objects;

/** 試験の見本の {@code R}。ドメインは messaging と sample */
public final class R extends Robustive {

  public final Messaging messaging;
  public final Sample sample;

  /** 振る舞いは、あとで {@code set} で渡す形 */
  public R() {
    this(Requirements.plain());
  }

  /** ユースケースごとに、{@link Scenario} の作り方を渡す形 */
  public R(Requirements requirements) {
    super();
    this.messaging = new Messaging(requirements);
    this.sample = new Sample(requirements);
  }

  /** 回数の上限と時計を変える（試験のため） */
  public R(Requirements requirements, int stepLimit, InstantSource clock) {
    super(stepLimit, clock);
    this.messaging = new Messaging(requirements);
    this.sample = new Sample(requirements);
  }

  /** ユースケースごとの、{@link Scenario} の作り方。書かなければ、素の {@link Scenario}（振る舞いは set で渡す） */
  public record Requirements(
      ScenarioFactory<ListConversations, ResponseDirective> messaging_listConversations,
      ScenarioFactory<Countdown, ResponseDirective> sample_countdown) {

    public Requirements {
      Objects.requireNonNull(messaging_listConversations, "messaging_listConversations");
      Objects.requireNonNull(sample_countdown, "sample_countdown");
    }

    /** どのユースケースも、素の {@link Scenario} */
    public static Requirements plain() {
      return new Requirements(Scenario::new, Scenario::new);
    }

    public Requirements withMessaging_listConversations(
        ScenarioFactory<ListConversations, ResponseDirective> scenarioFactory) {
      return new Requirements(scenarioFactory, sample_countdown);
    }

    public Requirements withSample_countdown(
        ScenarioFactory<Countdown, ResponseDirective> scenarioFactory) {
      return new Requirements(messaging_listConversations, scenarioFactory);
    }
  }

  /** ドメイン messaging */
  public final class Messaging {
    public final ListConversationsCourses listConversations;

    private Messaging(Requirements requirements) {
      this.listConversations =
          new ListConversationsCourses(
              register(
                  "messaging", "listConversations", requirements.messaging_listConversations()));
    }
  }

  /** ドメイン sample */
  public final class Sample {
    public final CountdownCourses countdown;

    private Sample(Requirements requirements) {
      this.countdown =
          new CountdownCourses(register("sample", "countdown", requirements.sample_countdown()));
    }
  }
}
