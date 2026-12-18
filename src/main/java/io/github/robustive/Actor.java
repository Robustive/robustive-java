package io.github.robustive;

/**
 * ユースケースを実行する者（Robustive-ts の {@code IActor}）。利用側（プロダクト）が、アクターの種類（たとえば、だれでもない人、
 * サインインした人）ごとに、これを実装する。メソッドを持たない、印だけの型。
 *
 * <p>権限を確かめるのは、{@link Robustive#register} に渡した {@link Authorizer} と、委譲の {@link
 * ScenarioDelegate#authorize} の 2 つ（{@link Usecase#interactedBy} が、流す頭で、両方の AND を取る）。アクターから種別を取る口は、
 * 利用側（生成物）が、自分のアクターの型に置く。ここで見るのは、始めのシーン × アクターの粒度まで。引数に対する権限は、入口と、振る舞いが確かめる。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts の {@code IActor} の {@code user}、{@code canAccessPage}、{@code
 * kind} は、置いていない（バックエンドの実行の仕組みには、要らない。アクターの持つ値と種別は、実装する側が、自分の部品で持つ）。
 */
public interface Actor {}
