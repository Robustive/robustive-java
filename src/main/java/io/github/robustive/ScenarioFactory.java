package io.github.robustive;

/**
 * {@link Scenario} の作り方。{@link Robustive#register} で、ユースケースごとに登録する。{@code R.…シーン(値)} を呼ぶたびに、1 回呼ばれる。
 *
 * <p>Robustive-ts に当たる型は無い（Robustive-ts の {@code ScenarioFactory} は、コースごとにシーンの名前から {@code Usecase} を作る、
 * 内の仕組みで、これとは別のもの）。<b>Robustive-ts と変えている所</b>: Robustive-ts は、{@code Scenario} の
 * コンストラクタ（クラス）を登録する。Java では、作り方（{@code (domain, usecase, id) -> Scenario}）を登録する。振る舞いが、DB などの口を
 * 持つので、それを閉じ込めて渡せるように。素の {@code Scenario} でよいときは {@code Scenario::new}。
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
@FunctionalInterface
public interface ScenarioFactory<S extends Scenes, D> {

  /**
   * 新しい {@link Scenario} を作る。
   *
   * @param domain ドメインの名前
   * @param usecase ユースケースの名前
   * @param id 実行の id
   */
  Scenario<S, D> create(String domain, String usecase, String id);
}
