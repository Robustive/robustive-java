package io.github.robustive;

import java.util.Objects;

/**
 * 失敗の種類（{@link InteractResult.Failure} が持つ）。sealed なので、{@code switch} で、漏れなく扱える（{@code default} を書かない）。
 *
 * <p>Robustive-ts と、利用側（プロダクト）の TypeScript の側との対応と、利用側（プロダクト）の Usecase API で返す状態の番号の例:
 *
 * <table>
 *   <caption>失敗の種類</caption>
 *   <tr><th>種類</th><th>Robustive-ts と、利用側の TypeScript の側</th><th>Usecase API</th></tr>
 *   <tr><td>{@link NotAuthorized}</td><td>Robustive-ts の {@code ActorNotAuthorizedToInteractIn}（reject）</td><td>401</td></tr>
 *   <tr><td>{@link NoSuchScene}</td><td>利用側の、シーンが見つからない、という系の誤り</td><td>404</td></tr>
 *   <tr><td>{@link NotRunHere}</td><td>利用側の、この実行環境で動かしてはいけないシーン、という系の誤り</td><td>500</td></tr>
 *   <tr><td>{@link NotImplementedYet}</td><td>雛形の印（{@code NotImplementedYet: <場所>}。robustive-harness-ts の {@code scaffold} が、骨組みに書く）</td><td>500</td></tr>
 *   <tr><td>{@link BehaviorThrew}</td><td>Robustive-ts の {@code IScenarioDelegate.next} が返す Promise の reject</td><td>500</td></tr>
 *   <tr><td>{@link StepLimitExceeded}</td><td>（無い）</td><td>500</td></tr>
 * </table>
 *
 * <p>状態の番号を決めるのは、入口の側（ここでは、決めない）。
 */
public sealed interface FailureReason {

  /**
   * アクターが、このユースケースを、このシーンから始められない（{@link Authorizer} か、委譲の {@link ScenarioDelegate#authorize} が断り、
   * {@link ScenarioDelegate#unauthorized} が goal を返さなかった）。{@link ScenarioDelegate#next} は、1 つも呼んでいない（入口から始めたときは、
   * {@link ScenarioDelegate#validateEntry} は呼んだ）
   */
  record NotAuthorized() implements FailureReason {}

  /**
   * シナリオに無いシーン、入口の無いシーン（ゴールや、フロントのシーンを、入口として指した場合を含む）。
   *
   * @param error 振り分けが投げたもの
   */
  record NoSuchScene(SceneNotFound error) implements FailureReason {
    public NoSuchScene {
      Objects.requireNonNull(error, "error");
    }
  }

  /**
   * この実行環境では動かないシーン（バックエンドでの、フロントのシーン）に着いた。
   *
   * @param error 振り分けが投げたもの
   */
  record NotRunHere(ShouldNotRunHere error) implements FailureReason {
    public NotRunHere {
      Objects.requireNonNull(error, "error");
    }
  }

  /**
   * 骨組みのまま、まだ書いていない振る舞いに着いた。
   *
   * @param error 骨組みが投げたもの
   */
  record NotImplementedYet(io.github.robustive.NotImplementedYet error) implements FailureReason {
    public NotImplementedYet {
      Objects.requireNonNull(error, "error");
    }
  }

  /**
   * 振る舞い（入口を含む）が、例外を投げた。もとの例外を、そのまま持つ（包まない）。{@link InterruptedException} のときは、{@link
   * Usecase#interactedBy} が、スレッドの割り込みの印を、立て直してある。
   *
   * @param error 投げられたもの
   */
  record BehaviorThrew(Exception error) implements FailureReason {
    public BehaviorThrew {
      Objects.requireNonNull(error, "error");
    }
  }

  /**
   * 振る舞いを呼んだ回数が、上限に着いても、止まらなかった（回り続けないための止め。Robustive-ts には無い）。
   *
   * @param limit 上限（振る舞いを呼ぶ回数。入口を含む）
   */
  record StepLimitExceeded(int limit) implements FailureReason {}
}
