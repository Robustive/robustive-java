package io.github.robustive;

/**
 * 名前から作った {@link Usecase} の、委譲を作るもの（Robustive-ts 1.3.0 の {@code DelegateProvider}）。{@link
 * Robustive#usecaseFrom(String, String, String, String, RawValues, DelegateProvider)} に渡す。ドメインとユースケースの名前が
 * 登録にあるときだけ、その名前で、ちょうど 1 回呼ばれる。
 *
 * <p>ふつうは、生成物の {@code R.Delegates}（ユースケースごとに、型の決まったフィールドを持つ）を渡す。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts は、ドメインとユースケースの名前が型なので、返す委譲の型を、コンパイラが確かめる。
 * こちらは、名前が {@code String} なので、返す委譲の型（シーンと指示の型）を、確かめられない（{@link ScenarioDelegate}{@code <?, ?>}
 * を返す）。型を守りたいときは、生成物の {@code R.Delegates} を渡す。
 */
@FunctionalInterface
public interface DelegateProvider {

  /**
   * そのユースケースの委譲を作る。
   *
   * @param domain ドメインの名前（登録にあるもの）
   * @param usecase ユースケースの名前（登録にあるもの）
   * @return そのユースケースの委譲（{@code null} を返さない）
   */
  ScenarioDelegate<?, ?> delegateFor(String domain, String usecase);
}
