package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Authorizer;

/**
 * 試験の見本: 見本の {@code FACTORY} が {@code UsecaseFactory.of} に渡す、始めてよいかを確かめる関数。アクターの種別（{@link Actor#kind()}）を読んで
 * 答える、小さな表（コースとシーンは見ない）。サインインした人だけが、どこからでも始められる。サインインしていない人と、ゲストは、断る。見本の外の
 * 種別（知らない enum、{@code null}）も、断る。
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
