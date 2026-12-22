package io.github.robustive;

/**
 * シーンの印（ユースケースのシーンの、どれか。Robustive-ts の {@code Scenes} に当たる）。1 つのシーンの値は、Robustive-ts の
 * {@code Context} のうち、{@code scene} と {@code course} と引数の所に当たる。
 *
 * <p>生成したユースケースの sealed interface（そのユースケースのシーンの、どれか。TS で言う {@code Basics | Alternatives | Goals}）が
 * これを継ぎ、その中のコースの sealed interface（{@code Basics}、{@code Alternatives}、{@code Goals}。そのコースのシーンの、どれか）が、
 * コースの印（{@link Basic}、{@link Alternative}、{@link Goal}）のどれか 1 つを継ぐ。1 つのシーンは record（引数が、record の部品）で、
 * コースの sealed interface の中に置く（コースが違えば、同じ名前のシーンを置ける。シーンは、コースと名前の組で指す）。
 *
 * <pre>{@code
 * sealed interface ListConversations extends Scenes {
 *   sealed interface Basics extends ListConversations, Scenes.Basic {
 *     record ユーザは会話の一覧を開く() implements Basics {}
 *   }
 *   sealed interface Goals extends ListConversations, Scenes.Goal {
 *     record システムは会話の一覧を表示する(List<ConversationSummary> conversations) implements Goals {}
 *   }
 * }
 * }</pre>
 *
 * <p>この印は、メソッドを持たない（record の部品の名前と、ぶつからないように）。名前とコースは、{@link #nameOf} と {@link
 * #courseOf} で引く。
 */
public interface Scenes {

  /** basics のシーンの印（basics のシーンの、どれか） */
  interface Basic extends Scenes {}

  /** alternatives のシーンの印（alternatives のシーンの、どれか） */
  interface Alternative extends Scenes {}

  /** goals のシーンの印（goals のシーンの、どれか。ここで、シナリオが止まる） */
  interface Goal extends Scenes {}

  /**
   * シーンの名前（定義の日本語のまま。record の名前）。Robustive-ts の {@code context.scene} に当たる。コースが違えば、同じ名前がありうるので、
   * シーンを指すときは、{@link #courseOf} と組にする
   */
  static String nameOf(Scenes scene) {
    return scene.getClass().getSimpleName();
  }

  /**
   * シーンのコース。Robustive-ts の {@code context.course} に当たる。コースの印が無いか、2 つ以上あるシーンは、生成の誤りなので、{@link
   * IllegalStateException}。
   */
  static Course courseOf(Scenes scene) {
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
