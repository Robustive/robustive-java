package io.github.robustive;

/**
 * 流す設定の置き場（static。インスタンスを作らない）。今は、振る舞いを呼ぶ回数の上限だけを持つ。
 *
 * <pre>{@code
 * Robustive.setStepLimit(50);     // 起動のとき、1 か所で。呼ばなければ DEFAULT_STEP_LIMIT（100）
 * Robustive.stepLimit();          // 今の値
 * }</pre>
 *
 * <p>上限は、{@link Usecase#interactedBy} が、流し始めるときに 1 回読む（流している途中で変えると、次に流すものから効く）。どこからでも
 * 変えられる 1 つの値なので、試験で変えたら、終わりに戻す。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts の {@code Robustive} は、{@code new Robustive(requirements)} で作る、生成物の
 * {@code R} の土台。Java では、{@code R} は型の入れ物（インスタンスを作らない）で、ユースケースを作る口は、ユースケースごとの定数
 * （{@link UsecaseFactory}）が持つ。上限は、Robustive-ts には無い（Java で足した、回り続けないための止め）。
 */
public final class Robustive {

  /** 振る舞いを呼ぶ回数の、既定の上限（1 回の実行で。入口を含む） */
  public static final int DEFAULT_STEP_LIMIT = 100;

  private static volatile int stepLimit = DEFAULT_STEP_LIMIT;

  private Robustive() {}

  /**
   * 振る舞いを呼ぶ回数の上限を変える。プロダクトが、起動のときに 1 か所で呼ぶ。
   *
   * @param stepLimit 上限（1 回の実行で。入口を含む。1 以上）
   * @throws IllegalArgumentException {@code stepLimit} が 1 未満
   */
  public static void setStepLimit(int stepLimit) {
    if (stepLimit < 1) {
      throw new IllegalArgumentException("上限は、1 以上: " + stepLimit);
    }
    Robustive.stepLimit = stepLimit;
  }

  /** 振る舞いを呼ぶ回数の、今の上限（変えていなければ {@link #DEFAULT_STEP_LIMIT}） */
  public static int stepLimit() {
    return stepLimit;
  }
}
