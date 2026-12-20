package io.github.robustive;

import java.util.Objects;

/**
 * 委譲（{@link ScenarioDelegate}）を包む土台。全部のユースケースに、同じ処理（後始末、記録、計測など）を足すために、委譲を包む。継いで、
 * 足したい所だけ上書きし、その中で {@code super.…} を呼ぶ。上書きしないメソッドは、引数をそのまま中の委譲へ渡し、中の結果（投げた例外も）を、
 * そのまま返す。
 *
 * <p><b>なぜライブラリが持つか</b>: {@link ScenarioDelegate} の {@link ScenarioDelegate#validateEntry}、{@link
 * ScenarioDelegate#authorize}、{@link ScenarioDelegate#unauthorized}、{@link ScenarioDelegate#complete} には、既定の実装がある。
 * 包む委譲を手で書くと、中へ回し忘れても、コンパイルが通り、既定の動きにすり替わる（{@code authorize} を忘れると、委譲の権限の確かめが、
 * いつも通る。{@code validateEntry} を忘れると、どの入口も {@link SceneNotFound} になる。{@code unauthorized} を忘れると、権限が無いときの
 * 行き先が消え、{@link FailureReason.NotAuthorized} になる）。あとで {@link ScenarioDelegate} にメソッドが足されたときも、手で書いた包みは、
 * 回し忘れた形になる。この型は、{@link ScenarioDelegate} の全部のメソッドを、中へ回す。
 *
 * <pre>{@code
 * final class CompletionRecorder<S extends Scenes, D> extends ScenarioDelegateWrapper<S, D> {
 *   CompletionRecorder(ScenarioDelegate<S, D> wrapped) {
 *     super(wrapped);
 *   }
 *
 *   @Override
 *   public void complete(InteractResult<S, D> result) {
 *     super.complete(result);
 *     log.info(result.domain() + "." + result.usecase() + " を終えた");
 *   }
 * }
 *
 * static <S extends Scenes, D> ScenarioDelegate<S, D> wrap(ScenarioDelegate<S, D> inner) {
 *   return new CompletionRecorder<>(inner);
 * }
 *
 * // 生成物の R の、型の付いた usecaseFrom に渡すとき: R.Delegates の Supplier を、ユースケースごとに包む
 * var delegates = new R.Delegates(
 *     new R.Delegates.Messaging(() -> wrap(new ListConversationsBehavior(deps))));
 *
 * // コースの型から流すとき: set に渡す前に包む
 * R.messaging.listConversations.basics.ユーザは会話の一覧を開く().set(wrap(behavior)).interactedBy(actor);
 * }</pre>
 *
 * @param <S> ユースケースのシーンの型
 * @param <D> 指示の型
 */
public abstract class ScenarioDelegateWrapper<S extends Scenes, D>
    implements ScenarioDelegate<S, D> {

  private final ScenarioDelegate<S, D> wrapped;

  /**
   * 中の委譲を受ける。
   *
   * @param wrapped 包む委譲（{@code null} にできない）
   * @throws NullPointerException {@code wrapped} が {@code null} のとき
   */
  protected ScenarioDelegateWrapper(ScenarioDelegate<S, D> wrapped) {
    this.wrapped = Objects.requireNonNull(wrapped, "wrapped");
  }

  /** 中の {@link ScenarioDelegate#next} を呼び、その結果を、そのまま返す。 */
  @Override
  public Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario)
      throws Exception {
    return wrapped.next(to, actor, scenario);
  }

  /** 中の {@link ScenarioDelegate#validateEntry} を呼び、その結果を、そのまま返す。 */
  @Override
  public Context<S, D> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario)
      throws Exception {
    return wrapped.validateEntry(actor, course, sceneName, raw, scenario);
  }

  /** 中の {@link ScenarioDelegate#authorize} を呼び、その結果を、そのまま返す。 */
  @Override
  public boolean authorize(
      Actor actor, String domain, String usecase, String course, String sceneName) {
    return wrapped.authorize(actor, domain, usecase, course, sceneName);
  }

  /** 中の {@link ScenarioDelegate#unauthorized} を呼び、その結果を、そのまま返す。 */
  @Override
  public Context<S, D> unauthorized(
      Actor actor, String course, String sceneName, Scenario<S, D> scenario) throws Exception {
    return wrapped.unauthorized(actor, course, sceneName, scenario);
  }

  /** 中の {@link ScenarioDelegate#complete} を呼ぶ。 */
  @Override
  public void complete(InteractResult<S, D> result) {
    wrapped.complete(result);
  }
}
