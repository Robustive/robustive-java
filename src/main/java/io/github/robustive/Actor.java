package io.github.robustive;

/**
 * ユースケースを実行する者（Robustive-ts の {@code IActor} の {@code isAuthorizedTo}）。利用側（プロダクト）が、アクターの
 * 種類（たとえば、だれでもない人、サインインした人）ごとに、これを実装する。
 *
 * <p>{@link Scenario#run} は、流す前に {@link #isAuthorizedTo} を呼び、{@code false} なら、振る舞いを 1 つも呼ばずに、{@link
 * FailureReason.NotAuthorized} で終える（Robustive-ts の {@code IScenarioDelegate.authorize} と、{@code
 * ActorNotAuthorizedToInteractIn} に当たる）。ここで見るのは、ユースケース × アクターの粒度まで。引数に対する権限は、入口と、振る舞いが
 * 確かめる。
 */
public interface Actor {

  /** このユースケースを、始めてよいか */
  boolean isAuthorizedTo(Usecase usecase);
}
