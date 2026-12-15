package io.github.robustive;

/**
 * ユースケースを実行する者（Robustive-ts の {@code IActor}）。利用側（プロダクト）が、アクターの種類（たとえば、だれでもない人、
 * サインインした人）ごとに、これを実装する。
 *
 * <p>{@link Usecase#interactedBy} は、これを直には呼ばない（Robustive-ts と同じ）。権限は、委譲の {@link
 * ScenarioDelegate#authorize} が決める。雛形の振る舞いの枠は、そこで {@link #isAuthorizedTo} を返す。ここで見るのは、ユースケース ×
 * アクターの粒度まで。引数に対する権限は、入口と、振る舞いが確かめる。
 *
 * <p>Robustive-ts の {@code IActor} の {@code user} と {@code canAccessPage} は、置いていない（バックエンドの実行の仕組みには、
 * 要らない。アクターの持つ値は、実装する側が、自分の部品で持つ）。
 */
public interface Actor {

  /**
   * このユースケースを、始めてよいか（Robustive-ts の {@code IActor.isAuthorizedTo}）。既定は、だれでも可。
   *
   * @param domain ドメインの名前
   * @param usecase ユースケースの名前
   */
  default boolean isAuthorizedTo(String domain, String usecase) {
    return true;
  }
}
