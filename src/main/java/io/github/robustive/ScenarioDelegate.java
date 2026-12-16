package io.github.robustive;

/**
 * シナリオの振る舞いを、{@link Scenario} に渡す委譲（Robustive-ts の {@code IScenarioDelegate}）。{@link #next} が要る。{@link
 * #entry}、{@link #authorize}、{@link #complete} は、任意（既定がある）。
 *
 * <p>ふつうは、雛形の振る舞いの枠（{@code <Usecase>BehaviorBase}）が実装し、{@link #next} と {@link #entry} を、シーンの型への
 * {@code switch}（{@code default} を書かない）と、入口の名前への {@code switch} の振り分けにする。手書きのクラスが、それを継いで、
 * シーンごとのメソッドを書く（定義にシーンを足すと、手書きのクラスが、コンパイルで落ちる）。渡し方は 2 通り: {@link
 * Scenario} を継いだクラスが、コンストラクタで {@link Scenario#setDelegate} する形と、流す前に {@link Usecase#set} で渡す形。
 *
 * <p><b>Robustive-ts と変えている所</b>:
 *
 * <ul>
 *   <li>止めて待つ形（同期）で書く。{@link #next} は、Robustive-ts の {@code Promise} でなく、コンテキストを、そのまま返す。振る舞いを、
 *       非同期の型に染めないため（上から下へ読め、例外とトランザクションが、そのまま使える）。呼び手を止めたくないときは、{@link
 *       Usecase#interactedByAsync}。
 *   <li>{@link #entry}（入口）を足した。外から来た、型の付いていない値（{@link RawValues}）を、シーンの record に、そのまま入れられないため。
 * </ul>
 *
 * <p>どの検査される例外を投げてもよい（{@link Usecase#interactedBy} が、{@link FailureReason.BehaviorThrew} にする。握りつぶさない）。
 * 決まった失敗は、次の例外で表す:
 *
 * <ul>
 *   <li>{@link SceneNotFound}: 入口に無い名前（ゴール、フロントのシーン、知らない名前を含む）
 *   <li>{@link ShouldNotRunHere}: この実行環境では動かないシーン（バックエンドでの、フロントのシーン）
 *   <li>{@link NotImplementedYet}: 骨組みのまま、まだ書いていない振る舞い
 * </ul>
 *
 * <p>全部のユースケースに同じ処理を足すために、委譲を包むときは、{@link ScenarioDelegateWrapper} を継ぐ。このインタフェースにメソッドを足すときは、
 * {@link ScenarioDelegateWrapper} にも、中へ回す実装を足す。
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public interface ScenarioDelegate<S extends Scene, D> {

  /**
   * シーンの振る舞いを流して、次のコンテキストを返す（Robustive-ts の {@code IScenarioDelegate.next}）。ゴールのシーンと、指示のある
   * コンテキストでは、呼ばれない（そこで止まる）。
   *
   * @param to いまのコンテキスト（この振る舞いを流すシーン）
   * @param actor 流しているアクター
   * @param scenario この実行の {@link Scenario}（ドメイン、ユースケース、id と、{@link Scenario#just}、{@link
   *     Scenario#withDirective}）
   */
  Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario) throws Exception;

  /**
   * 入口（最初の 1 歩。Robustive-ts には無い）。外から来た、まだ確かめていない値を受けて、形と権限を確かめ、確かめた値で目的のシーンへ進むか、
   * ゴールを返す。入口の無い名前は、{@link SceneNotFound} を投げる。既定は、どの名前も {@link SceneNotFound}。
   *
   * @param course コースの名前（外から来たまま。確かめていない）
   * @param sceneName シーンの名前（外から来たまま。確かめていない）
   * @param raw 本文の生の値
   * @param actor 流しているアクター
   * @param scenario この実行の {@link Scenario}
   */
  default Context<S, D> entry(
      String course, String sceneName, RawValues raw, Actor actor, Scenario<S, D> scenario)
      throws Exception {
    throw new SceneNotFound(
        Usecase.entryPathOf(scenario.domain(), scenario.usecase(), course, sceneName));
  }

  /**
   * このアクターが、このユースケースを始めてよいか（Robustive-ts の {@code IScenarioDelegate.authorize}）。既定は、だれでも可
   * （Robustive-ts と同じ）。{@code false} なら、{@link Usecase#interactedBy} は、振る舞いを 1 つも呼ばずに {@link
   * FailureReason.NotAuthorized} で終える。
   */
  default boolean authorize(Actor actor, String domain, String usecase) {
    return true;
  }

  /**
   * 1 回の実行の終わり（Robustive-ts の {@code IScenarioDelegate.complete}）。成功でも失敗でも（権限で断ったときも）、結果を返す前に、
   * ちょうど 1 回、呼ばれる。既定は、何もしない。投げると、{@link Usecase#interactedBy} から、そのまま出る（結果は返らない）。ログには、
   * シーンの名前と、コースと、失敗の種類を出し、シーンの値と、入口の生の値は出さない。
   */
  default void complete(InteractResult<S, D> result) {}
}
