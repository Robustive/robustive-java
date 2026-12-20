package example;

import io.github.robustive.InteractResult;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.ScenarioDelegateWrapper;
import io.github.robustive.Scenes;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 全部のユースケースに、同じ後始末を付ける見本。委譲を {@link ScenarioDelegateWrapper} で包み、{@code complete} だけ上書きする（中の
 * {@code complete} を呼んでから、渡された後始末を呼ぶ）。ほかのメソッド（権限の確かめ、入口、振る舞い）は、包みが、そのまま中へ回す。
 */
public final class CompletionRecorder {

  private CompletionRecorder() {}

  /** {@code complete} だけ上書きした包み */
  static final class Wrapper<S extends Scenes, D> extends ScenarioDelegateWrapper<S, D> {
    private final Consumer<? super InteractResult<?, ?>> onComplete;

    Wrapper(ScenarioDelegate<S, D> wrapped, Consumer<? super InteractResult<?, ?>> onComplete) {
      super(wrapped);
      this.onComplete = Objects.requireNonNull(onComplete, "onComplete");
    }

    @Override
    public void complete(InteractResult<S, D> result) {
      super.complete(result);
      onComplete.accept(result);
    }
  }

  /**
   * 1 つの委譲を包む（型の引数つき。シーンと指示の型は、包む前のまま）。生成物の {@code R.Delegates} の {@code Supplier} の中で呼ぶ
   * （{@code () -> wrap(new 振る舞い(), onComplete)}）
   */
  public static <S extends Scenes, D> ScenarioDelegate<S, D> wrap(
      ScenarioDelegate<S, D> inner, Consumer<? super InteractResult<?, ?>> onComplete) {
    return new Wrapper<>(inner, onComplete);
  }
}
