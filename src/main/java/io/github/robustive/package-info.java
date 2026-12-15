/**
 * 実行の仕組み（Robustive の Java 版の芽。TypeScript の {@code @robustive/robustive-ts} と、このリポジトリの
 * {@code scenarioDelegate.ts}、{@code backendScenarioDelegate.ts} に当たる）。純粋な Java で書く（JDK だけを読む。Spring、
 * JSON の道具、DB、HTTP の型を読まない。題材の言葉を持たない。SPEC 6.6 節）。
 *
 * <p>形:
 *
 * <ul>
 *   <li>シーンは、生成の sealed interface と record。{@link io.github.robustive.Scene} と、コースの印（{@link io.github.robustive.Scene.Basic}
 *       など）を継ぐ。
 *   <li>振る舞いは、{@link io.github.robustive.Choreography} を実装する（生成の抽象クラスを、手書きのクラスが継ぐ。D-36）。シーンを受けて、
 *       次の {@link io.github.robustive.Context} を返す。
 *   <li>{@link io.github.robustive.Scenario#run} が、権限を確かめてから、ゴールか、指示のあるコンテキストまで流し、{@link
 *       io.github.robustive.Result} を返して、{@link io.github.robustive.Completion} に 1 回だけ渡す。
 * </ul>
 *
 * <p>止めて待つ形で書く（D-36）。非同期の型を、口に出さない。どのスレッドから呼んでもよい（仕組みは、スレッドを作らず、状態を持たない）。
 */
package io.github.robustive;
