package io.github.robustive;

/**
 * ユースケースを実行する者（TypeScript の robustive-ts の {@code IActor} の {@code isAuthorizedTo}）。見本のアクター（だれでもない人、
 * サインインした人など）が、これを実装する。
 *
 * <p>{@link Scenario#run} は、流す前に {@link #isAuthorizedTo} を呼び、{@code false} なら、振る舞いを 1 つも呼ばずに、{@link
 * FailureReason.NotAuthorized} で終える（TypeScript の {@code IScenarioDelegate.authorize} と、{@code
 * ActorNotAuthorizedToInteractIn} に当たる）。ここで見るのは、ユースケース × アクターの粒度まで。引数に対する権限は、入口と、振る舞いが
 * 確かめる。
 */
public interface Actor {

  /** このユースケースを、始めてよいか */
  boolean isAuthorizedTo(Usecase usecase);
}
