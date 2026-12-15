package io.github.robustive;

import java.util.Objects;

/**
 * この実行環境では動かないシーン（バックエンドでの、フロントのシーン。TypeScript の {@code notImplemented} の口が投げる {@code
 * SystemErrorCode.scenesThatShouldNotRunInThisEnvironment}）。生成の振り分けが投げ、{@link Scenario#run} が {@link
 * FailureReason.NotRunHere} にする。
 */
public final class ShouldNotRunHere extends RuntimeException {

  private final String where;

  /**
   * @param where 場所の名前（{@link Usecase#pathOf} の形）。値を入れない
   */
  public ShouldNotRunHere(String where) {
    super("この実行環境では動かないシーン: " + where);
    this.where = Objects.requireNonNull(where, "where");
  }

  /** 場所の名前 */
  public String where() {
    return where;
  }
}
