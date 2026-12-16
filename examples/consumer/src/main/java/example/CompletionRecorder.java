package example;

import io.github.robustive.DelegateProvider;
import io.github.robustive.InteractResult;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.ScenarioDelegateWrapper;
import io.github.robustive.Scene;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 全部のユースケースに、同じ後始末を付ける見本。委譲を {@link ScenarioDelegateWrapper} で包み、{@code complete} だけ上書きする（中の
 * {@code complete} を呼んでから、渡された後始末を呼ぶ）。ほかのメソッド（権限の確かめ、入口、振る舞い）は、包みが、そのまま中へ回す。
 */
public final class CompletionRecorder {

  private CompletionRecorder() {}

  /** {@code complete} だけ上書きした包み */
  static final class Wrapper<S extends Scene, D> extends ScenarioDelegateWrapper<S, D> {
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

  /** 1 つの委譲を包む（型の引数つき。シーンと指示の型は、包む前のまま） */
  public static <S extends Scene, D> ScenarioDelegate<S, D> wrap(
      ScenarioDelegate<S, D> inner, Consumer<? super InteractResult<?, ?>> onComplete) {
    return new Wrapper<>(inner, onComplete);
  }

  /**
   * {@link DelegateProvider}（生成物の {@code R.Delegates} など）が作る、全部の委譲を包む。
   *
   * @param provider 包む前の委譲を作るもの
   * @param onComplete 1 回の実行が終わるたびに、中の {@code complete} のあとで、1 回呼ばれる
   */
  public static DelegateProvider wrapping(
      DelegateProvider provider, Consumer<? super InteractResult<?, ?>> onComplete) {
    Objects.requireNonNull(provider, "provider");
    Objects.requireNonNull(onComplete, "onComplete");
    return (domain, usecase) -> wrap(provider.delegateFor(domain, usecase), onComplete);
  }
}
