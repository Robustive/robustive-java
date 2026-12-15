/**
 * 実行の仕組み（Robustive の Java 版の、実行の仕組み。Robustive-ts（{@code @robustive/robustive-ts}）と、利用側（プロダクト）が
 * それに渡す、Robustive-ts の {@code IScenarioDelegate} の実装に当たる）。純粋な Java で書く（JDK だけを読む。Spring、JSON の道具、DB、HTTP の型を
 * 読まない。利用側の言葉を持たない。CLAUDE.md）。
 *
 * <p>形:
 *
 * <ul>
 *   <li>シーンは、生成の sealed interface と record。{@link io.github.robustive.Scene} と、コースの印（{@link io.github.robustive.Scene.Basic}
 *       など）を継ぐ。
 *   <li>振る舞いは、{@link io.github.robustive.Choreography} を実装する（生成の抽象クラスを、手書きのクラスが継ぐ。生成の所と、手書きの所が、ファイルで分かれる）。シーンを受けて、
 *       次の {@link io.github.robustive.Context} を返す。
 *   <li>振る舞いの {@link io.github.robustive.Choreography#interactedBy} で流す（Robustive-ts の {@code
 *       usecase.interactedBy(actor)}）。権限を確かめてから、ゴールか、指示のあるコンテキストまで流し、{@link
 *       io.github.robustive.Result} を返して、{@link io.github.robustive.Completion} に 1 回だけ渡す。中では {@link
 *       io.github.robustive.Scenario#run} を呼ぶ（回数の上限と時計を変えたいときは、こちらを直に使う）。
 * </ul>
 *
 * <p>利用側（プロダクト）が、ユースケースを外から呼べるようにする HTTP の入口（以下、Usecase API）は、{@link
 * io.github.robustive.Start#fromEntry} で、入口から始める（このライブラリは、HTTP の層を持たない）。
 *
 * <p>止めて待つ形で書く（振る舞いが、非同期の型に染まらないように）。非同期の型を、口に出さない。どのスレッドから呼んでもよい（仕組みは、スレッドを作らず、状態を持たない）。
 */
package io.github.robustive;
