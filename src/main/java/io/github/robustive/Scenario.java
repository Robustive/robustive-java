package io.github.robustive;

import java.util.Objects;

/**
 * 1 つのユースケースの振る舞いを持つ側（Robustive-ts の {@code Scenario}）。{@link Usecase} が、流すときに、これの {@link
 * #authorize}、{@link #entry}、{@link #next}、{@link #complete} を呼ぶ。
 *
 * <p>{@code R.…シーン(値)} を呼ぶたびに、登録した作り方（{@link ScenarioFactory}）で、新しく 1 つ作る（Robustive-ts の {@code new
 * scenario(domain, usecase, id)} と同じ）。振る舞いの持たせ方は 2 通り（Robustive-ts と同じ）:
 *
 * <ul>
 *   <li>このクラスを継いで、コンストラクタで {@link #setDelegate} する（か、{@link #next} などを上書きする）。作り方を、{@code R}
 *       を作るときに渡す。
 *   <li>素の {@code Scenario} のまま、流す前に {@link Usecase#set} で渡す。
 * </ul>
 *
 * 両方あるときは、あとから渡したもの（{@link Usecase#set}）が勝つ。
 *
 * <p>委譲が無いとき: {@link #next} と {@link #entry} は {@link IllegalStateException}（流すと {@link
 * FailureReason.BehaviorThrew}）。{@link #authorize} は {@code true}（だれでも可。Robustive-ts と同じ）。{@link #complete} は、何もしない。
 *
 * <p><b>Robustive-ts と変えている所</b>: {@link #next}、{@link #just}、{@link #withDirective} は、{@code Promise} でなく、
 * コンテキストを、そのまま返す（振る舞いを、非同期の型に染めないため）。入口（{@link #entry}）を足した（型の付いていない値を、シーンの
 * record に入れられないため）。Robustive-ts の {@code keys} と、コースごとのコンテキストの作り方（{@code basics} など）は、置いていない
 * （Java では、シーンの record を {@code new} で作る）。
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public class Scenario<S extends Scene, D> {

  private final String domain;
  private final String usecase;
  private final String id;
  private volatile ScenarioDelegate<S, D> delegate;

  /**
   * @param domain ドメインの名前
   * @param usecase ユースケースの名前
   * @param id 実行の id
   */
  public Scenario(String domain, String usecase, String id) {
    this.domain = Objects.requireNonNull(domain, "domain");
    this.usecase = Objects.requireNonNull(usecase, "usecase");
    this.id = Objects.requireNonNull(id, "id");
  }

  /** ドメインの名前（Robustive-ts の {@code Scenario.domain}） */
  public final String domain() {
    return domain;
  }

  /** ユースケースの名前（Robustive-ts の {@code Scenario.usecase}） */
  public final String usecase() {
    return usecase;
  }

  /** 実行の id（Robustive-ts の {@code Scenario.id}） */
  public final String id() {
    return id;
  }

  /** 委譲（Robustive-ts の {@code Scenario.delegate}）。無ければ {@code null} */
  public final ScenarioDelegate<S, D> delegate() {
    return delegate;
  }

  /** 委譲を渡す。前に渡したものは、置き換わる（Robustive-ts の {@code scenario.delegate = ...}） */
  public final void setDelegate(ScenarioDelegate<S, D> delegate) {
    this.delegate = delegate;
  }

  /**
   * 次のコンテキスト（Robustive-ts の {@code Scenario.next}）。委譲があれば、委譲の {@link ScenarioDelegate#next}。無ければ {@link
   * IllegalStateException}。
   */
  public Context<S, D> next(Context<S, D> to, Actor actor) throws Exception {
    ScenarioDelegate<S, D> current = delegate;
    if (current == null) {
      throw noDelegate();
    }
    return current.next(to, actor, this);
  }

  /**
   * 入口（Robustive-ts には無い）。委譲があれば、委譲の {@link ScenarioDelegate#entry}。無ければ {@link IllegalStateException}。
   */
  public Context<S, D> entry(String course, String sceneName, RawValues raw, Actor actor)
      throws Exception {
    ScenarioDelegate<S, D> current = delegate;
    if (current == null) {
      throw noDelegate();
    }
    return current.entry(course, sceneName, raw, actor, this);
  }

  /**
   * このアクターが、このユースケースを始めてよいか（Robustive-ts の {@code Scenario.authorize}）。委譲があれば、委譲の {@link
   * ScenarioDelegate#authorize}。無ければ {@code true}（だれでも可）。
   */
  public boolean authorize(Actor actor) {
    ScenarioDelegate<S, D> current = delegate;
    return current == null || current.authorize(actor, domain, usecase);
  }

  /**
   * 1 回の実行の終わり（Robustive-ts の {@code Scenario.complete}）。委譲があれば、委譲の {@link ScenarioDelegate#complete}。無ければ、
   * 何もしない。
   */
  public void complete(InteractResult<S, D> result) {
    ScenarioDelegate<S, D> current = delegate;
    if (current != null) {
      current.complete(result);
    }
  }

  /** 指示を添えずに、次のシーンへ（Robustive-ts の {@code Scenario.just}） */
  public final Context<S, D> just(S next) {
    return Context.just(next);
  }

  /** 指示を添えて、次のシーンへ。シナリオは、そこで止まる（Robustive-ts の {@code Scenario.withDirective}） */
  public final Context<S, D> withDirective(S next, D directive) {
    return Context.withDirective(next, directive);
  }

  private IllegalStateException noDelegate() {
    return new IllegalStateException("振る舞い（ScenarioDelegate）が渡されていない: " + domain + "." + usecase);
  }
}
