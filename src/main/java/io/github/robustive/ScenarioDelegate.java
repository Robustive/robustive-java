package io.github.robustive;

/**
 * シナリオの振る舞い（Robustive-ts の {@code IScenarioDelegate}）。{@link Usecase#set} で渡す。{@link #next} が要る。{@link
 * #validateEntry}、{@link #authorize}、{@link #unauthorized}、{@link #complete} は、任意（既定がある）。
 *
 * <p>ふつうは、道具が作る {@code <Usecase>Delegate} が実装し、{@link #next} を、シーンの型への {@code switch}（{@code default} を
 * 書かない）に、{@link #validateEntry} と {@link #unauthorized} を、コースとシーンの名前の組への {@code switch} にして、手書きのクラス
 * {@code <Usecase>Behavior} のフィールド（{@code scenes}、{@code endpoints}、{@code unauthorized}）のメソッドへ振り分ける。手書きのクラスは、
 * 何も継がない {@code final} クラスで、口の束とアクターを受けて作る（{@code new <Usecase>Delegate(actor -> new <Usecase>Behavior(deps,
 * actor))}）。定義にシーンを足すと、手書きのクラスが、コンパイルで落ちる。
 *
 * <p>次のシーンは、{@code Context.just(new ユースケース.コース.シーン(値))} で作る。ドメインとユースケースの名前は、生成物の定数（{@code
 * FACTORY.domain()}、{@code FACTORY.usecase()}）から、実行の id は {@link Usecase#currentId()} で読む。
 *
 * <p><b>Robustive-ts と変えている所</b>:
 *
 * <ul>
 *   <li>止めて待つ形（同期）で書く。{@link #next} は、Robustive-ts の {@code Promise} でなく、コンテキストを、そのまま返す。振る舞いを、
 *       非同期の型に染めないため（上から下へ読め、例外とトランザクションが、そのまま使える）。呼び手を止めたくないときは、{@link
 *       Usecase#interactedByAsync}。
 *   <li>{@link #validateEntry}（入口）を足した。外から来た、型の付いていない値（{@link RawValues}）を、シーンの record に、そのまま入れられないため。
 *   <li>メソッドは、最後の引数 {@code scenario} を受けない（実行の id は {@link Usecase#currentId()}）。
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
public interface ScenarioDelegate<S extends Scenes, D> {

  /**
   * シーンの振る舞いを流して、次のコンテキストを返す（Robustive-ts の {@code IScenarioDelegate.next}）。ゴールのシーンと、指示のある
   * コンテキストでは、呼ばれない（そこで止まる）。
   *
   * @param to いまのコンテキスト（この振る舞いを流すシーン）
   * @param actor 流しているアクター
   */
  Context<S, D> next(Context<S, D> to, Actor actor) throws Exception;

  /**
   * 入口（最初の 1 歩。Robustive-ts には無い）。役目は、外から来た、まだ確かめていない生の値の形を確かめて、始めのシーンを作ること
   * （雛形の規約では、来た値の形のチェックだけ。アクターを見ない。名義をシーンに足さない。名義は、同じ名前のシーンの本体が、アクターから取る）。
   * 始めのシーンを作れないとき（値の形が正しくない）は、そのことを表すゴール（または指示つきのシーン）を返す。入口の無い名前は、{@link SceneNotFound} を投げる。既定は、どの名前も {@link
   * SceneNotFound}（場所は、流れている {@link Usecase} の {@link Usecase#entryPathOf}。流れの外で呼ぶと {@link IllegalStateException}）。
   *
   * <p>振り分けは、コースとシーンの名前の組で行う（コースが違えば、同じ名前のシーンを置ける）。
   *
   * <p>入口から始めたときは、<b>権限の確かめ（{@link Authorizer#canAuthorize} と {@link #authorize}）より先</b>に、だれに対しても呼ばれる
   * （返したシーンが、始めのシーンになる）。ここが失敗する（投げる、{@code null} を返す）と、権限を確かめずに、その失敗で終える。
   * 終わりのシーン（{@link Context#isTerminal()}: ゴールか、指示つき）を返すと、権限を確かめずに（{@link Authorizer}、{@link #authorize}、
   * {@link #unauthorized} を呼ばずに）、そのシーンで終える（ふつうの成功。{@link InteractResult.Success#unauthorized()} は {@code
   * false}）。表を通らないので、ここで返すゴールは、値の理由のものだけにする（アクターを見て返さない。データを引いて返さない）。権限の無い相手にも走るので、
   * 副作用を書かない。
   *
   * <p>行き先を書く所は 2 つ: ここ（始めのシーンを作れないとき）と、{@link #unauthorized}（作れたが、表か {@link #authorize} が許して
   * いないとき）。
   *
   * @param actor 流しているアクター（権限は、まだ確かめていない）。道具が作る {@code <Usecase>Delegate} は、手書きのクラスを、このアクター
   *     から作る（{@code of(actor)}）ために使う
   * @param course コースの名前（外から来たまま。確かめていない）
   * @param sceneName シーンの名前（外から来たまま。確かめていない）
   * @param raw 本文の生の値
   */
  default Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw)
      throws Exception {
    throw new SceneNotFound(Usecase.running().entryPathOf(course, sceneName));
  }

  /**
   * このアクターが、このコースのこのシーンから、ユースケースを始めてよいか（Robustive-ts の {@code IScenarioDelegate.authorize}）。既定は、
   * だれでも可（Robustive-ts と同じ）。
   *
   * <p>{@link Usecase#interactedBy}、{@link Usecase#interactedByAsync}、{@link Usecase#progress} を呼ぶたびに、1 回呼ばれる（入口の 1 歩
   * を除く。D-48。Robustive-ts と同じ）。続きを、別のアクターで流したときにも効く。まだ進んでいないときは、{@link UsecaseFactory#of} に渡した
   * {@link Authorizer} が先に呼ばれ、それが {@code false} なら、これは呼ばれない（ここで {@code true} を返しても、{@link Authorizer} の
   * 拒否は覆せない。AND）。進んだあとは、これだけ。{@code false} なら、{@link #unauthorized} が、同じ名前で呼ばれる。
   *
   * @param actor 流しているアクター
   * @param domain ドメインの名前
   * @param usecase ユースケースの名前
   * @param course まだ進んでいなければ、始めのコースの名前（入口から始めたときは、外から来たまま。{@link #validateEntry} が返したシーンの
   *     コースではない）。進んだあとは、今のコンテキストのコース
   * @param sceneName まだ進んでいなければ、始めのシーンの名前（入口から始めたときは、外から来たまま）。進んだあとは、今のコンテキストのシーン
   */
  default boolean authorize(
      Actor actor, String domain, String usecase, String course, String sceneName) {
    return true;
  }

  /**
   * 権限が無かったときの行き先（Robustive-ts 1.5.0 の {@code IScenarioDelegate.unauthorized}）。{@link Authorizer#canAuthorize}
   * か {@link #authorize} が {@code false} のときだけ、1 回呼ばれる（呼ぶたびに確かめるので、続きを流したときにも呼ばれうる）。既定は {@code null}（行き先なし）。
   *
   * <p>goals のシーン（{@link Scenes#courseOf} が {@link Course#goals}）のコンテキストを返すと、{@link Usecase#interactedBy}
   * は、成功（{@link InteractResult.Success#unauthorized()} が {@code true}）で終え、通った並びは {@code [始めのシーン, 返したもの]}。
   * {@code null} か、goals でないシーン（指示が付いていても）を返すと、{@link FailureReason.NotAuthorized} の失敗で終え、通った並びは
   * {@code [始めのシーン]}（{@link Usecase#progress} は {@link ActorNotAuthorized} を投げる）。投げたときは、{@link #next} が投げたときと
   * 同じ種類の失敗になる。
   *
   * <p><b>Robustive-ts と変えている所</b>: 行き先が無いとき、Robustive-ts の {@code interactedBy} は {@code
   * ActorNotAuthorizedToInteractIn} を投げ、{@code complete} を呼ばない。Java の {@link Usecase#interactedBy} は、{@link
   * FailureReason.NotAuthorized} の失敗を返し、{@link #complete} を呼ぶ。
   *
   * @param actor 流しているアクター
   * @param course コースの名前（{@link #authorize} に渡したのと同じ）
   * @param sceneName シーンの名前（{@link #authorize} に渡したのと同じ）
   * @return goals のシーンのコンテキスト。行き先が無ければ {@code null}
   */
  default Context<S, D> unauthorized(Actor actor, String course, String sceneName)
      throws Exception {
    return null;
  }

  /**
   * 1 回の実行の終わり（Robustive-ts の {@code IScenarioDelegate.complete}）。{@link Usecase#interactedBy} で、成功でも失敗でも（権限で
   * 断ったときも、権限が無く goal で終えたときも）、結果を返す前に、ちょうど 1 回、呼ばれる（{@link Usecase#progress} では呼ばれない）。
   * 既定は、何もしない。投げると、{@link Usecase#interactedBy} から、そのまま出る（結果は返らない）。ログには、シーンの名前と、コースと、
   * 失敗の種類を出し、シーンの値と、入口の生の値は出さない。
   */
  default void complete(InteractResult<S, D> result) {}
}
