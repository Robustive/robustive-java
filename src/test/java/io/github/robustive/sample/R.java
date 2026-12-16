// 試験の見本（生成物の形に揃えて、手で書いたもの）。補完の効く R.ドメイン.ユースケース.コース.シーン(値)
package io.github.robustive.sample;

import io.github.robustive.DelegateProvider;
import io.github.robustive.Robustive;
import io.github.robustive.Scenario;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.ScenarioFactory;
import java.time.InstantSource;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** 試験の見本の {@code R}。ドメインは messaging と sample */
public final class R extends Robustive {

  /** ドメイン messaging */
  public final Messaging messaging;

  /** ドメイン sample */
  public final Sample sample;

  /** 振る舞いは、あとで {@code set} で渡す形 */
  public R() {
    this(Requirements.plain());
  }

  /** ユースケースごとに、{@link Scenario} の作り方を渡す形 */
  public R(Requirements requirements) {
    super();
    Objects.requireNonNull(requirements, "requirements");
    this.messaging = new Messaging(requirements.messaging());
    this.sample = new Sample(requirements.sample());
  }

  /** 回数の上限と時計を変える（試験のため） */
  public R(Requirements requirements, int stepLimit, InstantSource clock) {
    super(stepLimit, clock);
    Objects.requireNonNull(requirements, "requirements");
    this.messaging = new Messaging(requirements.messaging());
    this.sample = new Sample(requirements.sample());
  }

  /**
   * ユースケースごとの、{@link Scenario} の作り方（ドメインごとに入れ子）。書かなければ、素の {@link Scenario}（振る舞いは set で渡す）
   */
  public record Requirements(Messaging messaging, Sample sample) {

    public Requirements {
      Objects.requireNonNull(messaging, "messaging");
      Objects.requireNonNull(sample, "sample");
    }

    /** どのユースケースも、素の {@link Scenario} */
    public static Requirements plain() {
      return new Requirements(Messaging.plain(), Sample.plain());
    }

    /** ドメイン messaging の作り方を変える */
    public Requirements withMessaging(UnaryOperator<Messaging> change) {
      return new Requirements(change.apply(this.messaging), this.sample);
    }

    /** ドメイン sample の作り方を変える */
    public Requirements withSample(UnaryOperator<Sample> change) {
      return new Requirements(this.messaging, change.apply(this.sample));
    }

    /** ドメイン messaging の、ユースケースごとの {@link Scenario} の作り方 */
    public record Messaging(
        ScenarioFactory<ListConversations, ResponseDirective> listConversations) {
      public Messaging {
        Objects.requireNonNull(listConversations, "listConversations");
      }

      /** どのユースケースも、素の {@link Scenario} */
      public static Messaging plain() {
        return new Messaging(Scenario::new);
      }

      public Messaging withListConversations(
          ScenarioFactory<ListConversations, ResponseDirective> scenarioFactory) {
        return new Messaging(scenarioFactory);
      }
    }

    /** ドメイン sample の、ユースケースごとの {@link Scenario} の作り方 */
    public record Sample(ScenarioFactory<Countdown, ResponseDirective> countdown) {
      public Sample {
        Objects.requireNonNull(countdown, "countdown");
      }

      /** どのユースケースも、素の {@link Scenario} */
      public static Sample plain() {
        return new Sample(Scenario::new);
      }

      public Sample withCountdown(ScenarioFactory<Countdown, ResponseDirective> scenarioFactory) {
        return new Sample(scenarioFactory);
      }
    }
  }

  /**
   * ユースケースごとの、委譲の作り方（ドメインごとに入れ子）。{@code usecaseFrom} に渡す。フィールドごとに型が決まっているので、取り違えるとコンパイルの誤り。
   * 名前が見つかったユースケースの {@link Supplier} だけが、1 回呼ばれる
   */
  public record Delegates(Messaging messaging, Sample sample) implements DelegateProvider {

    public Delegates {
      Objects.requireNonNull(messaging, "messaging");
      Objects.requireNonNull(sample, "sample");
    }

    /** ドメイン messaging の、ユースケースごとの振る舞いの作り方 */
    public record Messaging(
        Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations) {
      public Messaging {
        Objects.requireNonNull(listConversations, "listConversations");
      }
    }

    /** ドメイン sample の、ユースケースごとの振る舞いの作り方 */
    public record Sample(Supplier<ScenarioDelegate<Countdown, ResponseDirective>> countdown) {
      public Sample {
        Objects.requireNonNull(countdown, "countdown");
      }
    }

    @Override
    public ScenarioDelegate<?, ?> delegateFor(String domain, String usecase) {
      return switch (domain) {
        case "messaging" ->
            switch (usecase) {
              case "listConversations" -> this.messaging.listConversations().get();
              default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
            };
        case "sample" ->
            switch (usecase) {
              case "countdown" -> this.sample.countdown().get();
              default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
            };
        default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
      };
    }
  }

  /** ドメイン messaging */
  public final class Messaging {
    public final ListConversationsCourses listConversations;

    private Messaging(Requirements.Messaging requirements) {
      this.listConversations =
          new ListConversationsCourses(
              register("messaging", "listConversations", requirements.listConversations()));
    }
  }

  /** ドメイン sample */
  public final class Sample {
    public final CountdownCourses countdown;

    private Sample(Requirements.Sample requirements) {
      this.countdown =
          new CountdownCourses(register("sample", "countdown", requirements.countdown()));
    }
  }
}
