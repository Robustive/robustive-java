package io.github.robustive;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * 振る舞いの置き場。{@link UsecaseFactory}（生成物の {@code FACTORY}）を鍵にして、振る舞いの作り方（{@code Supplier}）を入れ、流す {@link
 * Usecase} から、型の付いたまま引く。作ったあとは、変えられない（{@link #builder()} で作る）。
 *
 * <pre>{@code
 * DelegateMap delegateMap = DelegateMap.builder()
 *     .put(R.Messaging.ListConversations.FACTORY, () -> new ListConversationsDelegate(actor -> new ListConversationsBehavior(deps, actor)))   // S、D が合わないと、コンパイルが止まる
 *     .build();
 * delegateMap.requireAll(R.FACTORIES);           // 起動のとき: 入れ忘れの確かめ
 *
 * // プロダクトの trigger
 * public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
 *   return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
 * }
 * }</pre>
 *
 * <p>鍵は、{@code FACTORY} そのもの（同じ名前で作った別の {@link UsecaseFactory} は、別の鍵）。本番の組み立ては、雛形が生成する「全部の
 * ユースケースの作り方を引数で受けて、{@code DelegateMap} を返す口」（入れ忘れが、コンパイルで止まる）。試験や、一部だけ入れるときは、
 * {@link #builder()}。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts の {@code usecaseFrom} の {@code delegateProvider} に当たる。Java は、ユースケースの
 * 作り方とは別に持ち、{@link Usecase#set} で渡す（振る舞いの渡し方は、{@code set} だけ）。
 */
public final class DelegateMap {

  /** 鍵の {@code FACTORY} と、同じ {@code S}、{@code D} の作り方（{@link Builder#put} が、型を合わせて入れる） */
  private final Map<UsecaseFactory<?, ?>, Supplier<?>> suppliers;

  private DelegateMap(Map<UsecaseFactory<?, ?>, Supplier<?>> suppliers) {
    this.suppliers = suppliers;
  }

  /** 空の作り手 */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * 流す {@link Usecase} の振る舞いを、新しく作って返す。呼ぶたびに、入れた作り方（{@code Supplier}）を 1 回呼ぶ。
   *
   * @param usecase 流す {@code Usecase}
   * @return そのユースケースの振る舞い
   * @throws IllegalStateException そのユースケースの振る舞いが入っていない（文に、ドメインとユースケースの名前を出す）
   * @throws NullPointerException {@code usecase} が {@code null}。作り方が {@code null} を返した
   */
  public <S extends Scenes, D> ScenarioDelegate<S, D> get(Usecase<S, D> usecase) {
    Objects.requireNonNull(usecase, "usecase");
    Supplier<?> supplier = suppliers.get(usecase.factory());
    if (supplier == null) {
      throw new IllegalStateException("振る舞いが入っていない: " + usecase);
    }
    // 型は、Builder#put が、鍵の S、D と合わせて入れている（キャストは、ここだけ）
    @SuppressWarnings("unchecked")
    Supplier<ScenarioDelegate<S, D>> typed = (Supplier<ScenarioDelegate<S, D>>) supplier;
    return Objects.requireNonNull(typed.get(), () -> "振る舞いの作り方が、null を返した: " + usecase);
  }

  /**
   * 一覧の全部のユースケースの振る舞いが、入っているかを確かめる（起動のときに呼ぶ）。
   *
   * @param factories 確かめる一覧（生成物の {@code R.FACTORIES}）
   * @throws IllegalStateException 入っていないものがある（文に、全部を {@code ドメイン.ユースケース} で挙げる）
   */
  public void requireAll(UsecaseFactoryMap<?> factories) {
    Objects.requireNonNull(factories, "factories");
    List<String> missing =
        factories.factories().stream()
            .filter(factory -> !suppliers.containsKey(factory))
            .map(UsecaseFactory::toString)
            .toList();
    if (!missing.isEmpty()) {
      throw new IllegalStateException("振る舞いが入っていない: " + String.join(", ", missing));
    }
  }

  /** {@link DelegateMap} の作り手 */
  public static final class Builder {

    private final Map<UsecaseFactory<?, ?>, Supplier<?>> suppliers = new LinkedHashMap<>();

    private Builder() {}

    /**
     * 1 つのユースケースの、振る舞いの作り方を入れる。
     *
     * @param factory ユースケースの {@code FACTORY}
     * @param supplier 振る舞いの作り方（{@link DelegateMap#get} のたびに、1 回呼ぶ）
     * @return 自分
     * @throws NullPointerException 引数のどれかが {@code null}
     * @throws IllegalArgumentException 同じ {@code factory} を、2 回入れた
     */
    public <S extends Scenes, D> Builder put(
        UsecaseFactory<S, D> factory, Supplier<ScenarioDelegate<S, D>> supplier) {
      Objects.requireNonNull(factory, "factory");
      Objects.requireNonNull(supplier, "supplier");
      if (suppliers.containsKey(factory)) {
        throw new IllegalArgumentException("同じユースケースを、2 回入れた: " + factory);
      }
      suppliers.put(factory, supplier);
      return this;
    }

    /** 作る。作ったものは、このあと作り手に入れても、変わらない */
    public DelegateMap build() {
      return new DelegateMap(Collections.unmodifiableMap(new LinkedHashMap<>(suppliers)));
    }
  }
}
