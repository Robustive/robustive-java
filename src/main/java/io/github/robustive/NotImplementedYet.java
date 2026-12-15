package io.github.robustive;

import java.util.Objects;

/**
 * 骨組みのまま、まだ書いていない振る舞い（名前と、{@link #getMessage()} の文字の形は、TypeScript の雛形の印に揃える）。雛形（robustive-harness-ts の
 * {@code scaffold} が作る骨組み）の中身は {@code throw new NotImplementedYet(...)}。流すと、{@link Usecase#interactedBy} が {@link
 * FailureReason.NotImplementedYet} にする（握りつぶさない）。残したまま、済みにしない（検査が落ちる）。
 *
 * <p>{@link #getMessage()} は {@code NotImplementedYet: <場所>}。場所の文字の形は、確かめない（受け取った文字を、そのまま持つ）。
 */
public final class NotImplementedYet extends RuntimeException {

  private final String where;

  /**
   * @param where 場所の名前（{@link Usecase#pathOf} か {@link Usecase#entryPathOf} の形）
   */
  public NotImplementedYet(String where) {
    super("NotImplementedYet: " + Objects.requireNonNull(where, "where"));
    this.where = where;
  }

  /** 場所の名前 */
  public String where() {
    return where;
  }
}
