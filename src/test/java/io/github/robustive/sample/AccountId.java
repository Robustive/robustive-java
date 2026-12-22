// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import java.util.Objects;

/** 試験の見本: 会員の id（名前つきの型。包んだ id） */
public record AccountId(String value) {

  public AccountId {
    Objects.requireNonNull(value, "value");
  }
}
