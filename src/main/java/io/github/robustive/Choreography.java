package io.github.robustive;

/**
 * 1 回の実行で、シーンごとの振る舞いを呼ぶ口（TypeScript の {@code IScenarioDelegate.next} と、{@code
 * BackendScenarioDelegate} の、最初の 1 歩を入口（{@code endpoints}）へ振り向ける所に当たる）。
 *
 * <p>ふつうは、生成の抽象クラス（{@code <Usecase>BehaviorBase}）が実装し、{@link #next} と {@link #entry} を {@code final} の
 * 振り分け（シーンの型への {@code switch}。{@code default} を書かない）にする。手書きのクラスが、それを継いで、シーンごとの abstract
 * のメソッドを書く（生成の所と、手書きの所が、ファイルで分かれ、定義にシーンを足すと、手書きのクラスが、コンパイルで落ちる）。1 回の実行ごとに、アクターと口を持って作る（TypeScript の {@code (actor, scenario) => behavior}）。
 *
 * <p>振る舞いは、止めて待つ形で書く。どの検査される例外を投げてもよい（{@link Scenario#run} が、{@link
 * FailureReason.BehaviorThrew} にする。握りつぶさない）。決まった失敗は、次の例外で表す:
 *
 * <ul>
 *   <li>{@link SceneNotFound}: 入口に無い名前（ゴール、フロントのシーン、知らない名前を含む）
 *   <li>{@link ShouldNotRunHere}: この実行環境では動かないシーン（バックエンドでの、フロントのシーン）
 *   <li>{@link NotImplementedYet}: 骨組みのまま、まだ書いていない振る舞い
 * </ul>
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public interface Choreography<S extends Scene, D> {

  /** このユースケースの名前 */
  Usecase usecase();

  /**
   * シーンの振る舞いを流して、次のコンテキストを返す（TypeScript の behavior の、シーンの名前の関数）。ゴールのシーンでは、呼ばれない
   * （{@link Scenario#run} は、ゴールか、指示のあるコンテキストで止まる）。
   */
  Context<S, D> next(S scene) throws Exception;

  /**
   * 入口（最初の 1 歩。TypeScript の behavior の {@code endpoints} の、同じ名前の関数）。外から来た、まだ確かめていない値を受けて、
   * 形と権限を確かめ、確かめた値で目的のシーンへ進むか、ゴールを返す。入口の無い名前は、{@link SceneNotFound} を投げる。
   *
   * @param course コースの名前（外から来たまま。確かめていない）
   * @param sceneName シーンの名前（外から来たまま。確かめていない）
   * @param raw 本文の生の値
   */
  Context<S, D> entry(String course, String sceneName, RawValues raw) throws Exception;
}
