package io.github.robustive;

/**
 * 名前から作った {@link Usecase} の、委譲を作るもの（Robustive-ts 1.3.0 の {@code DelegateProvider}）。{@link
 * Robustive#usecaseFrom(String, String, String, String, RawValues, DelegateProvider)} に渡す。ドメインとユースケースの名前が
 * 登録にあるときだけ、その名前で、ちょうど 1 回呼ばれる。
 *
 * <p>生成物を通さずに、名前だけで流すときの口。ラムダか、手で書いたクラスで渡す。生成物の {@code R.Delegates} は、これを実装しない
 * （{@code R.Delegates} は、生成物の {@code R} が持つ、型の付いた {@code usecaseFrom(…, R.Delegates)} に渡す）。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts は、ドメインとユースケースの名前が型なので、返す委譲の型を、コンパイラが確かめる。
 * こちらは、名前が {@code String} なので、返す委譲の型（シーンと指示の型）を、確かめられない（{@link ScenarioDelegate}{@code <?, ?>}
 * を返す）。型を守りたいときは、生成物の {@code R} が持つ、型の付いた {@code usecaseFrom(…, R.Delegates)} を使う（ユースケースごとに、
 * 型の決まったフィールドを持つ {@code R.Delegates} を受け、指示の型が付いたまま返す）。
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
