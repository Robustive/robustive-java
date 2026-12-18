// 利用側の見本（生成物の形に揃えて、手で書いたもの）。補完の効く R.ドメイン.ユースケース.コース.シーン(値)
package example;

import example.messaging.ListConversations;
import example.messaging.ListConversationsCourses;
import example.messaging.ResponseDirective;
import io.github.robustive.RawValues;
import io.github.robustive.Robustive;
import io.github.robustive.Scenario;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.ScenarioFactory;
import io.github.robustive.Usecase;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * 利用側の見本の {@code R}。ドメインは messaging。ユースケースごとに、見本の確かめる関数（{@link SampleAuthorizer}）を {@code register}
 * に渡す。{@code R.<ドメイン>.<ユースケース>.<コース>.<シーン>(値)} で、流せる {@code Usecase}
 * を作る。名前と生の値からは {@code usecaseFrom}（振る舞いは {@link Delegates} で渡す。返る {@code Usecase} は、指示の型が付いたまま）
 */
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
   * ユースケースごとの、振る舞いの作り方（ドメインごとに入れ子）。{@code R} の {@code usecaseFrom} に渡す。フィールドごとに型が決まっているので、
   * 取り違えるとコンパイルの誤り。名前が見つかったユースケースの {@link Supplier} だけが、1 回呼ばれる
   */
  public record Delegates(Messaging messaging) {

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
  }

  /**
   * 名前と生の値から、入口から始める {@link Usecase} を作り、そのユースケースの振る舞いを {@code delegates} から渡す（中は、ドメイン → ユースケースの
   * {@code switch} で、{@link UsecaseFactory#usecaseFrom} を呼び、型の付いたまま {@code set} する。指示の型が付いたまま返る）。ドメインかユースケースの名前が null か、登録に無ければ、空（{@link Supplier} は呼ばない）。見つかれば、
   * そのユースケースの {@link Supplier} だけを、1 回呼ぶ
   */
  public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
      String domain,
      String usecase,
      String course,
      String sceneName,
      RawValues raw,
      Delegates delegates) {
    Objects.requireNonNull(delegates, "delegates");
    return switch (domain) {
      case "messaging" ->
          switch (usecase) {
            case "listConversations" ->
                Optional.of(
                    this.messaging
                        .listConversationsFactory
                        .usecaseFrom(course, sceneName, raw)
                        .set(delegates.messaging().listConversations().get()));
            case null, default -> Optional.empty();
          };
      case null, default -> Optional.empty();
    };
  }

  /** ドメイン messaging */
  public final class Messaging {

    /** 会話の一覧を見る（messaging.listConversations） */
    public final ListConversationsCourses listConversations;

    /** messaging.listConversations の {@code register} の結果（コースの型と、{@code usecaseFrom} が使う） */
    private final UsecaseFactory<ListConversations, ResponseDirective> listConversationsFactory;

    private Messaging(Requirements.Messaging requirements) {
      this.listConversationsFactory =
          register(
              "messaging",
              "listConversations",
              requirements.listConversations(),
              new SampleAuthorizer());
      this.listConversations = new ListConversationsCourses(this.listConversationsFactory);
    }
  }
}
