// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

/** シーンの結果に添える指示（添えると、シナリオは、そこで止まる） */
public sealed interface ResponseDirective {
  record responseWith(long statusCode) implements ResponseDirective {}
}
