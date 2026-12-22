// 生成物の形に揃えて、手で書いたもの（本物の生成物ではない。雛形の頭は「生成物。手で直さない（robustive scaffold で作り直す）」）
package io.github.robustive.sample;

import io.github.robustive.Actor;

/**
 * 値を確かめて返す（sample.relay）を、始めてよいかを確かめる関数（定義の {@code static authorizations}）。
 * {@code Relay.FACTORY} が持つ
 */
public final class RelayAuthorizer {
  private RelayAuthorizer() {}

  /**
   * アクターの種別が、コース {@code course} のシーン {@code sceneName} から始めてよいか。種別が {@code ActorKind} でなければ
   * （知らない enum、null）、断る。並びに無い種別は、断る
   */
  public static boolean canAuthorize(Actor actor, String course, String sceneName) {
    if (!(actor.kind() instanceof ActorKind kind)) {
      return false;
    }
    return switch (kind) {
      case member ->
          switch (course + "." + sceneName) {
            case "basics.システムは値を確かめる", "alternatives.システムは値を確かめる" -> true;
            default -> false;
          };
      case nobody, guest -> false;
    };
  }
}
