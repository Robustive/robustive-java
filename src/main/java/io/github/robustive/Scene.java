package io.github.robustive;

/**
 * シーンの印（TypeScript の robustive-ts の {@code Context} のうち、{@code scene} と {@code course} と引数の所に当たる）。
 *
 * <p>生成したユースケースの sealed interface がこれを継ぎ、その中のコースの sealed interface（{@code Basics}、{@code
 * Alternatives}、{@code Goals}）が、コースの印（{@link Basic}、{@link Alternative}、{@link Goal}）のどれか 1 つを継ぐ。シーンは
 * record（引数が、record の部品）。
 *
 * <pre>{@code
 * public sealed interface ListConversations extends Scene {
 *   sealed interface Basics extends ListConversations, Scene.Basic {}
 *   sealed interface Goals extends ListConversations, Scene.Goal {}
 *   record ユーザは会話の一覧を開く() implements Basics {}
 *   ...
 * }
 * }</pre>
 *
 * <p>この印は、メソッドを持たない（record の部品の名前と、ぶつからないように）。名前とコースは、{@link #nameOf} と {@link
 * #courseOf} で引く。
 */
public interface Scene {

  /** basics のシーンの印 */
  interface Basic extends Scene {}

  /** alternatives のシーンの印 */
  interface Alternative extends Scene {}

  /** goals のシーンの印（ここで、シナリオが止まる） */
  interface Goal extends Scene {}

  /** シーンの名前（定義の日本語のまま。record の名前）。TypeScript の {@code context.scene} に当たる */
  static String nameOf(Scene scene) {
    return scene.getClass().getSimpleName();
  }

  /**
   * シーンのコース。TypeScript の {@code context.course} に当たる。コースの印が無いか、2 つ以上あるシーンは、生成の誤りなので、{@link
   * IllegalStateException}。
   */
  static Course courseOf(Scene scene) {
    boolean basic = scene instanceof Basic;
    boolean alternative = scene instanceof Alternative;
    boolean goal = scene instanceof Goal;
    int marks = (basic ? 1 : 0) + (alternative ? 1 : 0) + (goal ? 1 : 0);
    if (marks != 1) {
      throw new IllegalStateException(
          "シーンには、コースの印が 1 つだけ要る: " + scene.getClass().getName() + "（印の数 " + marks + "）");
    }
    if (goal) {
      return Course.goals;
    }
    return alternative ? Course.alternatives : Course.basics;
  }
}
