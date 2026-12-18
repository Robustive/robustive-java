// 利用側の見本（手で書いたもの）。見本。雛形の形は、robustive-harness-ts が決める
package example;

import example.messaging.SampleActor;
import io.github.robustive.Actor;
import io.github.robustive.Authorizer;

/**
 * 見本の、始めてよいかを確かめる関数（{@code R} が {@code register} の 4 つめに渡す）。見本のアクター（{@link SampleActor}）の種類を見て
 * 答える、小さな表。コースとシーンは見ない（どの種類も、始められるなら、どのシーンからでも）。見本の外のアクターは、断る。
 *
 * <p>見本。雛形の形（種別の enum、種別ごとの、コースと入口のシーンの表）は、robustive-harness-ts が決める。
 */
public final class SampleAuthorizer implements Authorizer {

  @Override
  public boolean canAuthorize(Actor actor, String course, String sceneName) {
    if (!(actor instanceof SampleActor sample)) {
      return false;
    }
    return switch (sample) {
      case SampleActor.Nobody _ -> false;
      case SampleActor.SignedIn _ -> true;
      case SampleActor.Guest _ -> true;
    };
  }
}
