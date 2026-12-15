package io.github.robustive;

import java.util.Objects;

/**
 * シナリオに無いシーン、入口の無いシーン（利用側（プロダクト）の TypeScript の側では、シーンが見つからない、という系の誤り。Usecase API では 404。存在を隠す）。
 * 生成の振り分けが投げ、{@link Usecase#interactedBy} が {@link FailureReason.NoSuchScene} にする。
 */
public final class SceneNotFound extends RuntimeException {

  private final String where;

  /**
   * @param where 場所の名前（{@link Usecase#entryPathOf} か {@link Usecase#pathOf} の形）。値を入れない
   */
  public SceneNotFound(String where) {
    super("シーンが無い: " + where);
    this.where = Objects.requireNonNull(where, "where");
  }

  /** 場所の名前 */
  public String where() {
    return where;
  }
}
