/**
 * 実行の仕組み（Robustive の Java 版。できることは、Robustive-ts（{@code @robustive/robustive-ts}）に揃え、形は、Java で単純にできる所は
 * 単純にする）。純粋な Java で書く（JDK だけを読む。Spring、JSON の道具、DB、HTTP の型を読まない。利用側の言葉を持たない）。
 *
 * <p>流れ:
 *
 * <ol>
 *   <li>生成物が、ユースケースごとに、シーンの型（sealed interface と record。コースの中に入れ子）と、名前と権限の関数を束ねた定数 {@code
 *       FACTORY}（{@link io.github.robustive.UsecaseFactory}）と、シーンと同じ名前の static なメソッドを持つ。生成物の {@code R} は、型の
 *       入れ物（インスタンスを作らない）で、{@code FACTORY} の一覧 {@code R.FACTORIES}（{@link io.github.robustive.UsecaseFactoryMap}）
 *       を持つ。
 *   <li>{@code R.ドメイン.ユースケース.コース.シーン(値)}（{@code new} なし）で、{@link io.github.robustive.Usecase} を得る。{@code new}
 *       を付けると、シーンの値。外から来た名前と生の値からは、{@code R.FACTORIES.usecaseFrom(…)}（見つからなければ、空）。
 *   <li>振る舞い（{@link io.github.robustive.ScenarioDelegate}）は、振る舞いの置き場（{@link io.github.robustive.DelegateMap}）から
 *       引き、{@link io.github.robustive.Usecase#set} で渡す。全部のユースケースに同じ処理を足すときは、委譲を {@link
 *       io.github.robustive.ScenarioDelegateWrapper} で包む。
 *   <li>{@link io.github.robustive.Usecase#interactedBy} で流す。始めのシーンを決め（入口からなら、入口を呼び）、権限（{@link
 *       io.github.robustive.Authorizer} と、委譲の {@link io.github.robustive.ScenarioDelegate#authorize} の AND）を確かめてから、
 *       ゴールか、指示のあるコンテキストまで流し、{@link io.github.robustive.InteractResult} を返す。権限が無ければ、委譲の {@link
 *       io.github.robustive.ScenarioDelegate#unauthorized} が返す goal で終えるか、断る。その前に、委譲の {@link
 *       io.github.robustive.ScenarioDelegate#complete} を 1 回だけ呼ぶ。続きを文脈で包むときは、{@code interactedBy(actor,
 *       recursiveWrapper)}。1 歩ずつ進めるときは、{@link io.github.robustive.Usecase#progress}。
 * </ol>
 *
 * <pre>{@code
 * public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
 *   return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
 * }
 *
 * trigger(R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する(accountId));
 * }</pre>
 *
 * <p>流す設定（振る舞いを呼ぶ回数の上限）は、{@link io.github.robustive.Robustive}（static）。実行の id は、振る舞いの中で {@link
 * io.github.robustive.Usecase#currentId()}。
 *
 * <p>振る舞いは、止めて待つ形（同期）で書く（振る舞いが、非同期の型に染まらないように）。非同期の型を使うのは、{@link
 * io.github.robustive.Usecase#interactedByAsync}（仮想スレッドで流す）の返り値だけ。
 */
package io.github.robustive;
