// 利用側の見本（手で書いたもの）。見本。雛形の形は、robustive-harness-ts が決める
package example;

import example.messaging.SampleActorKind;
import io.github.robustive.Actor;
import io.github.robustive.Authorizer;

/**
 * 見本の、始めてよいかを確かめる関数（ユースケースの {@code FACTORY} が {@code UsecaseFactory.of} の 3 つめに渡す）。アクターの種別（{@link Actor#kind()}）を読んで
 * 答える、小さな表。コースとシーンは見ない（サインインした人だけが、どのシーンからでも始められる。サインインしていない人と、ゲストは、断る）。
 * 見本の外の種別（知らない enum、{@code null}）も、断る。
 *
 * <p>見本。雛形の形（種別の enum、種別ごとの、コースと入口のシーンの表）は、robustive-harness-ts が決める。
 */
public final class SampleAuthorizer implements Authorizer {

  @Override
  public boolean canAuthorize(Actor actor, String course, String sceneName) {
    if (!(actor.kind() instanceof SampleActorKind kind)) {
      return false;
    }
    return switch (kind) {
      case NOBODY -> false;
      case MEMBER -> true;
      case GUEST -> false;
    };
  }
}
