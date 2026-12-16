// 利用側の見本（生成物の形に揃えて、手で書いたもの）。補完の効く R.ドメイン.ユースケース.コース.シーン(値)
package example;

import example.messaging.ListConversations;
import example.messaging.ListConversationsCourses;
import example.messaging.ResponseDirective;
import io.github.robustive.DelegateProvider;
import io.github.robustive.Robustive;
import io.github.robustive.Scenario;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.ScenarioFactory;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** 利用側の見本の {@code R}。ドメインは messaging */
public final class R extends Robustive {

  /** ドメイン messaging */
  public final Messaging messaging;

  /** 振る舞いは、あとで {@code set} で渡す形 */
  public R() {
    this(Requirements.plain());
  }

  /** ユースケースごとに、{@link Scenario} の作り方を渡す形 */
  public R(Requirements requirements) {
    super();
    Objects.requireNonNull(requirements, "requirements");
    this.messaging = new Messaging(requirements.messaging());
  }

  /**
   * ユースケースごとの、{@link Scenario} の作り方（ドメインごとに入れ子）。書かなければ、素の {@link Scenario}（振る舞いは set で渡す）
   */
  public record Requirements(Messaging messaging) {

    public Requirements {
      Objects.requireNonNull(messaging, "messaging");
    }

    /** どのユースケースも、素の {@link Scenario} */
    public static Requirements plain() {
      return new Requirements(Messaging.plain());
    }

    /** ドメイン messaging の作り方を変える */
    public Requirements withMessaging(UnaryOperator<Messaging> change) {
      return new Requirements(change.apply(this.messaging));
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
  }

  /**
   * ユースケースごとの、委譲の作り方（ドメインごとに入れ子）。{@code usecaseFrom} に渡す。フィールドごとに型が決まっているので、取り違えるとコンパイルの誤り。
   * 名前が見つかったユースケースの {@link Supplier} だけが、1 回呼ばれる
   */
  public record Delegates(Messaging messaging) implements DelegateProvider {

    public Delegates {
      Objects.requireNonNull(messaging, "messaging");
    }

    /** ドメイン messaging の、ユースケースごとの振る舞いの作り方 */
    public record Messaging(
        Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations) {
      public Messaging {
        Objects.requireNonNull(listConversations, "listConversations");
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
}
