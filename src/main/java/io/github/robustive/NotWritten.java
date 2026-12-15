package io.github.robustive;

import java.util.Objects;

/**
 * 骨組みのまま、まだ書いていない振る舞い（TypeScript の側には無い。TypeScript は、書き漏れを型の検査で止める）。ジェネレータが作る骨組みの
 * 中身は {@code throw new NotWritten(...)}。流すと、{@link Scenario#run} が {@link FailureReason.NotWrittenYet} にする（握りつぶさない）。
 * 残したまま、済みにしない（検査が落ちる）。
 */
public final class NotWritten extends RuntimeException {

  private final String where;

  /**
   * @param where 場所の名前（{@link Usecase#pathOf} か {@link Usecase#entryPathOf} の形）
   */
  public NotWritten(String where) {
    super("まだ書いていない振る舞い: " + where);
    this.where = Objects.requireNonNull(where, "where");
  }

  /** 場所の名前 */
  public String where() {
    return where;
  }
}
