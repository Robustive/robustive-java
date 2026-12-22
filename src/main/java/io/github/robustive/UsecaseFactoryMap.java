package io.github.robustive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * {@link UsecaseFactory}（生成物の {@code FACTORY}）の一覧。外から来た名前で、ユースケースを引く。生成物の {@code R} が、定数 {@code FACTORIES}
 * として持つ。作ったあとは、変えられない。
 *
 * <pre>{@code
 * // 生成物の R
 * public static final UsecaseFactoryMap<ResponseDirective> FACTORIES = UsecaseFactoryMap.of(
 *     Messaging.ListConversations.FACTORY, Messaging.AssignPredictions.FACTORY);
 *
 * // HTTP の層
 * Optional<Usecase<?, ResponseDirective>> usecase = R.FACTORIES.usecaseFrom(domain, usecaseName, course, sceneName, raw);
 * if (usecase.isEmpty()) return notFound();      // 404
 * InteractResult<?, ResponseDirective> result = trigger(usecase.get());
 * }</pre>
 *
 * <p>バックエンドにシーンの型が無いユースケース（フロントの中だけのもの）は、載せない。名前で叩かれたら、定義に無い名前と同じく、空。
 *
 * <p><b>Robustive-ts と変えている所</b>: Robustive-ts の {@code R.usecaseFrom} と {@code R.keys} に当たる。Robustive-ts は、{@code R}
 * のインスタンスが持つ。Java は、{@code FACTORY} を並べた一覧が持つ。委譲を作るもの（Robustive-ts の {@code delegateProvider}）は受けない
 * （振る舞いは、返った {@code Usecase} に、{@link DelegateMap} から引いて {@link Usecase#set} する）。
 *
 * @param <D> 指示の型（一覧に載せるユースケースで、同じ）
 */
public final class UsecaseFactoryMap<D> {

  private final Map<String, Map<String, UsecaseFactory<?, D>>> byName;
  private final List<UsecaseFactory<?, D>> factories;

  private UsecaseFactoryMap(
      Map<String, Map<String, UsecaseFactory<?, D>>> byName, List<UsecaseFactory<?, D>> factories) {
    this.byName = byName;
    this.factories = factories;
  }

  /**
   * 一覧を作る。並べた順が、{@link #domains()} と {@link #usecasesOf} の順になる。
   *
   * @param factories ユースケースごとの {@code FACTORY}
   * @throws NullPointerException {@code factories} か、その要素が {@code null}
   * @throws IllegalArgumentException 同じドメインとユースケースの名前が、2 つある
   */
  @SafeVarargs
  public static <D> UsecaseFactoryMap<D> of(UsecaseFactory<?, D>... factories) {
    Objects.requireNonNull(factories, "factories");
    Map<String, Map<String, UsecaseFactory<?, D>>> byName = new LinkedHashMap<>();
    List<UsecaseFactory<?, D>> listed = new ArrayList<>();
    for (UsecaseFactory<?, D> factory : factories) {
      Objects.requireNonNull(factory, "factory");
      Map<String, UsecaseFactory<?, D>> usecases =
          byName.computeIfAbsent(factory.domain(), domain -> new LinkedHashMap<>());
      if (usecases.putIfAbsent(factory.usecase(), factory) != null) {
        throw new IllegalArgumentException("同じ名前のユースケースが、2 つある: " + factory);
      }
      listed.add(factory);
    }
    byName.replaceAll((domain, usecases) -> Collections.unmodifiableMap(usecases));
    return new UsecaseFactoryMap<>(Collections.unmodifiableMap(byName), List.copyOf(listed));
  }

  /**
   * 外から来た名前と生の値から、入口から始める {@link Usecase} を作る（見つかった {@code FACTORY} の {@link UsecaseFactory#usecaseFrom}）。
   *
   * <p>ドメインかユースケースの名前が {@code null} か、一覧に無ければ、空（投げない。HTTP の層では 404 にする）。コースとシーンの名前は、ここでは
   * 確かめない（入口の無い名前は、流したときの {@link FailureReason.NoSuchScene}）。
   *
   * @param domain ドメインの名前
   * @param usecase ユースケースの名前
   * @param course 始めのコースの名前（外から来たまま）
   * @param sceneName 入口のシーンの名前（外から来たまま）
   * @param raw 本文の生の値
   * @return 作った {@code Usecase}。見つからなければ空
   * @throws NullPointerException 名前が見つかり、{@code course}、{@code sceneName}、{@code raw} のどれかが {@code null}
   */
  public Optional<Usecase<?, D>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw) {
    UsecaseFactory<?, D> factory = find(domain, usecase);
    if (factory == null) {
      return Optional.empty();
    }
    return Optional.<Usecase<?, D>>of(factory.usecaseFrom(course, sceneName, raw));
  }

  /** 載っているドメインの名前（並べた順。変えられない） */
  public Set<String> domains() {
    return Collections.unmodifiableSet(new LinkedHashSet<>(byName.keySet()));
  }

  /** ドメインに載っているユースケースの名前（並べた順。変えられない）。知らないドメインなら、空 */
  public Set<String> usecasesOf(String domain) {
    Map<String, UsecaseFactory<?, D>> usecases = domain == null ? null : byName.get(domain);
    return usecases == null
        ? Set.of()
        : Collections.unmodifiableSet(new LinkedHashSet<>(usecases.keySet()));
  }

  /** 載っている {@code FACTORY}（並べた順。{@link DelegateMap#requireAll} が読む） */
  List<UsecaseFactory<?, D>> factories() {
    return factories;
  }

  private UsecaseFactory<?, D> find(String domain, String usecase) {
    if (domain == null || usecase == null) {
      return null;
    }
    Map<String, UsecaseFactory<?, D>> usecases = byName.get(domain);
    return usecases == null ? null : usecases.get(usecase);
  }
}
