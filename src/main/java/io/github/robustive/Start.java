package io.github.robustive;

import java.util.Objects;

/**
 * シナリオの始め方（TypeScript の {@code R.<domain>.<usecase>.<course>.<scene>(値)} で作る、最初のコンテキストと、{@code
 * BackendScenarioDelegate} の {@code entry} の旗に当たる）。
 *
 * @param <S> ユースケースのシーンの型
 */
public sealed interface Start<S extends Scene> {

  /** シーンから始める（中から流すとき。最初のコンテキストは、このシーン。指示は無い） */
  static <S extends Scene> Start<S> fromScene(S scene) {
    return new FromScene<>(scene);
  }

  /** 入口から始める（Usecase API。外から来た、コースとシーンの名前と、本文の生の値） */
  static <S extends Scene> Start<S> fromEntry(String course, String sceneName, RawValues raw) {
    return new FromEntry<>(course, sceneName, raw);
  }

  /**
   * シーンから始める。
   *
   * @param scene 最初のシーン
   */
  record FromScene<S extends Scene>(S scene) implements Start<S> {
    public FromScene {
      Objects.requireNonNull(scene, "scene");
    }
  }

  /**
   * 入口から始める。最初の 1 歩は {@link Choreography#entry}。
   *
   * @param course コースの名前（外から来たまま）
   * @param sceneName シーンの名前（外から来たまま）
   * @param raw 本文の生の値
   */
  record FromEntry<S extends Scene>(String course, String sceneName, RawValues raw)
      implements Start<S> {
    public FromEntry {
      Objects.requireNonNull(course, "course");
      Objects.requireNonNull(sceneName, "sceneName");
      Objects.requireNonNull(raw, "raw");
    }
  }
}
