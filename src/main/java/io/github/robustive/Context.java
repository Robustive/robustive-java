package io.github.robustive;

import java.util.Objects;

/**
 * シーンと、添えた指示（TypeScript の robustive-ts の {@code Context<Z, Directive>}。{@code scene}、{@code course}、引数、{@code
 * directive}）。振る舞いは、次のシーンを、これに包んで返す。
 *
 * <p>指示（{@code directive}）があると、シナリオは、そこで止まる（robustive-ts と同じ。ゴールでなくても止まる）。指示が無いときは
 * {@code null}。
 *
 * @param <S> ユースケースのシーンの型（生成の sealed interface）
 * @param <D> 指示の型（生成の sealed interface。題材では {@code ResponseDirective}）
 * @param scene シーン（null にできない）
 * @param directive 添えた指示。無ければ {@code null}
 */
public record Context<S extends Scene, D>(S scene, D directive) {

  public Context {
    Objects.requireNonNull(scene, "scene");
  }

  /** 指示を添えない（TypeScript の {@code scenario.just(...)}） */
  public static <S extends Scene, D> Context<S, D> just(S scene) {
    return new Context<>(scene, null);
  }

  /** 指示を添える。シナリオは、ここで止まる（TypeScript の {@code scenario.withDirective(...)}） */
  public static <S extends Scene, D> Context<S, D> withDirective(S scene, D directive) {
    return new Context<>(scene, Objects.requireNonNull(directive, "directive"));
  }

  /** 指示を添えたか */
  public boolean hasDirective() {
    return directive != null;
  }

  /** ここで止まるか（goals のシーンか、指示がある）。robustive-ts の {@code interactedBy} の止まる条件と同じ */
  public boolean isTerminal() {
    return scene instanceof Scene.Goal || directive != null;
  }

  /** シーンのコース */
  public Course course() {
    return Scene.courseOf(scene);
  }

  /** シーンの名前（定義の日本語） */
  public String sceneName() {
    return Scene.nameOf(scene);
  }
}
