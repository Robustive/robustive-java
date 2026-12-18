package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Authorizer;

/**
 * 試験の見本: 見本の {@code R} が {@code register} に渡す、始めてよいかを確かめる関数。アクターの種類だけを見る、小さな表（コースと
 * シーンは見ない）。だれでもない人は、どこからも始められない。サインインした人と、ゲストは、どこからでも始められる。見本の外のアクターは、断る。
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
