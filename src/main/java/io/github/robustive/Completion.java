package io.github.robustive;

/**
 * 実行の完了を受け取る口（TypeScript の robustive-ts の {@code IScenarioDelegate.complete} に当たる。このリポジトリでは、{@code
 * BackendScenarioDelegate.complete} が、値を含まない要約を、1 行のログに出す）。
 *
 * <p>{@link Scenario#run} は、成功でも失敗でも（権限で断ったときも）、結果を返す前に、ちょうど 1 回、呼ぶ。ユースケースに依らない
 * 1 つの受け口で、全部のユースケースを受けられるように、型の引数を持たない。
 *
 * <p>受け口は、投げない約束（投げると、{@link Scenario#run} から、そのまま出る。結果は返らない。2 回目は呼ばない）。ログには、
 * シーンの名前と、コースと、失敗の種類を出し、シーンの値と、入口の生の値は出さない（TypeScript の側と同じ）。
 */
@FunctionalInterface
public interface Completion {

  /** 何もしない受け口 */
  Completion NONE = result -> {};

  /** 完了を受け取る */
  void complete(Result<?, ?> result);
}
