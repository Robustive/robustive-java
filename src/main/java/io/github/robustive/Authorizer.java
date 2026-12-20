package io.github.robustive;

/**
 * 「このアクターが、このコースのこのシーンから、ユースケースを始めてよいか」を確かめる関数。生成物が、ユースケースの定数 {@code FACTORY}
 * を作るときに、{@link UsecaseFactory#of} に渡す。ライブラリは、アクターの種別も、権限の表の形も知らない。表は、生成物が持ち、これの中で引く。
 *
 * <p>{@link Usecase#interactedBy} は、流す頭で、始めのシーンが決まってから、これと、委譲の {@link ScenarioDelegate#authorize}
 * の両方を呼び、AND を取る（これが {@code false} なら、委譲の {@link ScenarioDelegate#authorize} は呼ばない。委譲は、これの拒否を
 * 覆せない）。呼ぶのは、{@link Usecase} が、まだ始めのシーンから進んでいないときだけ（途中で着いたシーンでは、呼ばない。委譲の {@link
 * ScenarioDelegate#authorize} は、流すたびに呼ぶ）。
 *
 * <p>だれでも通すときは、{@code (actor, course, sceneName) -> true} と書く。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts 1.5.0 は、アクターの {@code kind} と、権限の表（{@code static
 * authorizations}）を、ライブラリが持ち、ライブラリが表を引く。Java は、生成物が、種別と表を持ち、この関数を {@link UsecaseFactory#of}
 * に渡す（種別を enum のままにし、表の形を、公開の型にしないため）。
 */
@FunctionalInterface
public interface Authorizer {

  /**
   * このアクターが、このコースのこのシーンから、始めてよいか。
   *
   * @param actor 流すアクター
   * @param course 始めのコースの名前。入口から始めたときは、外から来たまま（確かめていない）
   * @param sceneName 始めのシーンの名前。入口から始めたときは、外から来たまま（確かめていない）
   * @return 始めてよければ {@code true}
   */
  boolean canAuthorize(Actor actor, String course, String sceneName);
}
