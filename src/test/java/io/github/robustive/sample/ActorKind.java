// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

/**
 * アクターの種別（定義の {@code static authorizations} の鍵を、定義の順に集めたもの）。定数の名前は、定義の文字のまま。
 * プロダクトのアクター（実行の仕組みの {@code Actor}）が、{@code kind()} で、どれか 1 つを返す
 */
public enum ActorKind {
  nobody,
  member,
  guest
}
