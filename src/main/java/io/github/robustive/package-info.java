/**
 * 実行の仕組み（Robustive の Java 版。型の名前と流れは、Robustive-ts（{@code @robustive/robustive-ts}）に揃える）。純粋な Java で書く
 * （JDK だけを読む。Spring、JSON の道具、DB、HTTP の型を読まない。利用側の言葉を持たない）。
 *
 * <p>流れ:
 *
 * <ol>
 *   <li>生成物の {@code R}（{@link io.github.robustive.Robustive} を継ぐ）を、配線のときに作る。ユースケースごとに、{@link
 *       io.github.robustive.Scenario} の作り方（{@link io.github.robustive.ScenarioFactory}）と、始めてよいかを確かめる関数（{@link
 *       io.github.robustive.Authorizer}。生成物が、権限の表から作る）を登録する。
 *   <li>{@code R.ドメイン.ユースケース.コース.シーン(値)} で、{@link io.github.robustive.Usecase} を得る（呼ぶたびに、新しい id と、新しい
 *       {@link io.github.robustive.Scenario}）。外から来た名前と生の値からは、{@link io.github.robustive.Robustive.UsecaseFactory#usecaseFrom}
 *       （コースとシーンの名前と生の値から。入口から。型の付いた {@code Usecase<S, D>} が返り、型の付いた委譲を {@link
 *       io.github.robustive.Usecase#set} できる）。ドメインとユースケースの名前（文字）から引くのは、生成物の {@code R} の {@code
 *       usecaseFrom(…, R.Delegates)}（知らないドメインかユースケースなら、空）で、中で、これを呼ぶ。
 *   <li>振る舞い（{@link io.github.robustive.ScenarioDelegate}）は、{@link io.github.robustive.Scenario} を継いだクラスが持つか、流す前に
 *       {@link io.github.robustive.Usecase#set} で渡す。名前から作るときは、生成物の {@code R} が持つ、型の付いた {@code
 *       usecaseFrom(…, R.Delegates)} で渡す（委譲の型を、コンパイラが確かめ、指示の型が付いたまま返る）。全部のユースケースに同じ処理を
 *       足すときは、委譲を {@link io.github.robustive.ScenarioDelegateWrapper} で包む。
 *   <li>{@link io.github.robustive.Usecase#interactedBy} で流す。始めのシーンを決め（入口からなら、入口を呼び）、権限（{@link
 *       io.github.robustive.Authorizer} と、委譲の {@link io.github.robustive.ScenarioDelegate#authorize} の AND）を確かめてから、
 *       ゴールか、指示のあるコンテキストまで流し、{@link io.github.robustive.InteractResult} を返す。権限が無ければ、委譲の {@link
 *       io.github.robustive.ScenarioDelegate#unauthorized} が返す goal で終えるか、断る。その前に、{@link
 *       io.github.robustive.Scenario#complete} を 1 回だけ呼ぶ。
 * </ol>
 *
 * <pre>{@code
 * R.messaging.listConversations.basics.ユーザは会話の一覧を開く().set(behavior).interactedBy(actor);
 * }</pre>
 *
 * <p>シーンは、生成の sealed interface と record。ユースケースの sealed interface が、シーンの印 {@link io.github.robustive.Scenes}
 * （ユースケースのシーンの、どれか。Robustive-ts の {@code Scenes} に当たる）を、コースの sealed interface が、コースの印（{@link
 * io.github.robustive.Scenes.Basic} など）を継ぐ。
 *
 * <p>振る舞いは、止めて待つ形（同期）で書く（振る舞いが、非同期の型に染まらないように）。非同期の型を使うのは、{@link
 * io.github.robustive.Usecase#interactedByAsync}（仮想スレッドで流す）の返り値だけ。
 */
package io.github.robustive;
