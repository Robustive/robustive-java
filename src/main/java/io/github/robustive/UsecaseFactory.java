package io.github.robustive;

import java.util.Objects;

/**
 * 1 つのユースケースの、名前と権限の関数を束ねたもの。{@link Usecase} を作る口を持つ。生成物が、ユースケースの sealed interface の中に、定数
 * {@code FACTORY} として置く。
 *
 * <pre>{@code
 * sealed interface ListConversations extends Scenes {
 *   UsecaseFactory<ListConversations, ResponseDirective> FACTORY =
 *       UsecaseFactory.of("messaging", "listConversations", ListConversationsAuthorizer::canAuthorize);
 *
 *   sealed interface Basics extends ListConversations, Scenes.Basic {
 *     record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}
 *
 *     static Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(AccountId accountId) {
 *       return FACTORY.create(new システムは参加している会話の一覧を取得する(accountId));
 *     }
 *   }
 * }
 * }</pre>
 *
 * <p>型引数 {@code S}、{@code D} が付いているので、振る舞いの置き場（{@link DelegateMap}）の鍵になり、入れる振る舞いの型を、コンパイラが
 * 確かめる。外から来た名前で引くときは、{@code FACTORY} を並べた一覧（{@link UsecaseFactoryMap}）。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts の {@code CourseSelector} と、中の {@code ScenarioFactory} に当たる（コースと
 * シーンの名前で選ぶ所は、生成物が、型と static なメソッドで持つ）。権限の表は、ライブラリが持たず、表を引く関数（{@link Authorizer}）を
 * 受ける。
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public final class UsecaseFactory<S extends Scenes, D> {

  private final String domain;
  private final String usecase;
  private final Authorizer authorizer;

  private UsecaseFactory(String domain, String usecase, Authorizer authorizer) {
    this.domain = domain;
    this.usecase = usecase;
    this.authorizer = authorizer;
  }

  /**
   * 束ねる。
   *
   * <p>{@code authorizer} は、このユースケースを、どのアクターが、どのコースのどのシーンから始めてよいかを確かめる関数（生成物が、権限の表から
   * 作る）。流す頭で、委譲の {@link ScenarioDelegate#authorize} と AND を取る（{@link Usecase#interactedBy}）。だれでも通すときは、
   * {@code (actor, course, sceneName) -> true} と書く。
   *
   * <p>同じ名前の二重は、ここでは見ない（一覧 {@link UsecaseFactoryMap#of} を作るときに見る）。
   *
   * @param domain ドメインの名前（空にできない）
   * @param usecase ユースケースの名前（空にできない）
   * @param authorizer 始めてよいかを確かめる関数
   * @throws NullPointerException 引数のどれかが {@code null}
   * @throws IllegalArgumentException ドメインか、ユースケースの名前が空
   */
  public static <S extends Scenes, D> UsecaseFactory<S, D> of(
      String domain, String usecase, Authorizer authorizer) {
    Objects.requireNonNull(domain, "domain");
    Objects.requireNonNull(usecase, "usecase");
    Objects.requireNonNull(authorizer, "authorizer");
    if (domain.isEmpty() || usecase.isEmpty()) {
      throw new IllegalArgumentException("ドメインと、ユースケースの名前は、空にできない");
    }
    return new UsecaseFactory<>(domain, usecase, authorizer);
  }

  /** ドメインの名前 */
  public String domain() {
    return domain;
  }

  /** ユースケースの名前 */
  public String usecase() {
    return usecase;
  }

  /**
   * シーンの値を持たせて、そのシーンから始める {@link Usecase} を作る（Robustive-ts の {@code R.ドメイン.ユースケース.コース.シーン(値)}）。
   * 呼ぶたびに、新しい {@code Usecase} と、新しい id。生成物の、シーンと同じ名前の static なメソッドが呼ぶ。
   *
   * @param scene 始めのシーン
   * @throws NullPointerException {@code scene} が {@code null}
   */
  public Usecase<S, D> create(S scene) {
    return Usecase.startingWith(this, scene);
  }

  /**
   * 外から来たコースとシーンの名前と、生の値から、入口から始める {@link Usecase} を作る。呼ぶたびに、新しい {@code Usecase} と、新しい id。
   *
   * <p>流したときの最初の 1 歩で、委譲の {@link ScenarioDelegate#validateEntry} が呼ばれ、生の値を確かめて、始めのシーンを作る（{@link
   * Usecase#startsFromEntry()} が {@code true}）。ユースケースが型で決まっている所で呼ぶので、{@code Usecase<S, D>} が返り、型の付いた
   * 委譲を {@link Usecase#set} できる。ドメインとユースケースの名前（文字）で引くのは、{@link UsecaseFactoryMap#usecaseFrom}。
   *
   * <p>コースとシーンの名前は、ここでは確かめない。入口の無い名前は、流したときに、振る舞いの {@link ScenarioDelegate#validateEntry} が {@link
   * SceneNotFound} を投げ、{@link FailureReason.NoSuchScene} の失敗になる（{@link ScenarioDelegate#validateEntry} は、権限の確かめより先に
   * 呼ばれるので、権限の無いアクターでも、この失敗になる）。
   *
   * @param course 始めのコースの名前（外から来たまま。確かめない）
   * @param sceneName 入口のシーンの名前（外から来たまま。確かめない）
   * @param raw 本文の生の値
   * @throws NullPointerException {@code course}、{@code sceneName}、{@code raw} のどれかが {@code null}
   */
  public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw) {
    return Usecase.fromEntry(this, course, sceneName, raw);
  }

  Authorizer authorizer() {
    return authorizer;
  }

  /** {@code ドメイン.ユースケース} */
  @Override
  public String toString() {
    return domain + "." + usecase;
  }
}
