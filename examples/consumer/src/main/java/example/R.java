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

/** 利用側の見本の {@code R}。ドメインは messaging */
public final class R extends Robustive {

  public final Messaging messaging;

  /** 振る舞いは、あとで {@code set} で渡す形 */
  public R() {
    this(Requirements.plain());
  }

  /** ユースケースごとに、{@link Scenario} の作り方を渡す形 */
  public R(Requirements requirements) {
    super();
    this.messaging = new Messaging(requirements);
  }

  /** ユースケースごとの、{@link Scenario} の作り方。書かなければ、素の {@link Scenario}（振る舞いは set で渡す） */
  public record Requirements(
      ScenarioFactory<ListConversations, ResponseDirective> messaging_listConversations) {

    public Requirements {
      Objects.requireNonNull(messaging_listConversations, "messaging_listConversations");
    }

    /** どのユースケースも、素の {@link Scenario} */
    public static Requirements plain() {
      return new Requirements(Scenario::new);
    }

    public Requirements withMessaging_listConversations(
        ScenarioFactory<ListConversations, ResponseDirective> scenarioFactory) {
      return new Requirements(scenarioFactory);
    }
  }

  /**
   * ユースケースごとの、委譲の作り方。{@code usecaseFrom} に渡す。フィールドごとに型が決まっているので、取り違えるとコンパイルの誤り。名前が見つかった
   * ユースケースの {@link Supplier} だけが、1 回呼ばれる
   */
  public record Delegates(
      Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> messaging_listConversations)
      implements DelegateProvider {

    public Delegates {
      Objects.requireNonNull(messaging_listConversations, "messaging_listConversations");
    }

    @Override
    public ScenarioDelegate<?, ?> delegateFor(String domain, String usecase) {
      return switch (domain + "." + usecase) {
        case "messaging.listConversations" -> messaging_listConversations.get();
        default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
      };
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
}
