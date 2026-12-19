package io.github.robustive;

/**
 * ユースケースを実行する者（Robustive-ts の {@code IActor}）。利用側（プロダクト）が、アクターの種類（たとえば、だれでもない人、
 * サインインした人）ごとに、これを実装する。
 *
 * <p>権限を確かめるのは、{@link Robustive#register} に渡した {@link Authorizer} と、委譲の {@link
 * ScenarioDelegate#authorize} の 2 つ（{@link Usecase#interactedBy} が、流す頭で、両方の AND を取る）。{@link Authorizer} は、
 * {@link #kind()} で種別を読んで、生成物の権限の表を引く。ここで見るのは、始めのシーン × アクターの粒度まで。引数に対する権限は、入口と、
 * 振る舞いが確かめる。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts の {@code IActor.kind} は文字。Java は enum（{@link #kind()} は {@code
 * Enum<?>}）。Robustive-ts の {@code IActor} の {@code user} と {@code canAccessPage} は、置いていない（バックエンドの実行の仕組みには、
 * 要らない。アクターの持つ値は、実装する側が、自分の部品で持つ）。
 */
public interface Actor {

  /**
   * アクターの種別（Robustive-ts 1.5.0 の {@code IActor.kind}）。利用側が、種別の enum を決め、戻りの型を狭めて書ける（{@code @Override
   * public ActorKind kind()}）。ライブラリは、どの enum かを知らず、自分では使わない（読むのは、生成物の {@link Authorizer}）。
   *
   * @return 種別
   */
  Enum<?> kind();
}
