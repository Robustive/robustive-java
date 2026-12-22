package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ActorKind;
import io.github.robustive.sample.SampleActor;
import org.junit.jupiter.api.Test;

/** {@link Actor}: 実装が要るのは {@code kind()} だけ。{@code canAccessPage} の既定は、見せない */
class ActorTest {

  @Test
  void 仮のアクターは_1行で書け_canAccessPageの既定はfalse() {
    Actor actor = () -> ActorKind.member;

    assertThat(actor.kind()).isEqualTo(ActorKind.member);
    assertThat(actor.canAccessPage("conversations")).isFalse();
    assertThat(actor.canAccessPage("")).isFalse();
    assertThat(actor.canAccessPage(null)).isFalse();
    assertThat(new SampleActor.SignedIn(new AccountId("a-1")).canAccessPage("conversations"))
        .isFalse();
  }

  @Test
  void canAccessPageは_上書きできる() {
    Actor admin =
        new Actor() {
          @Override
          public Enum<?> kind() {
            return ActorKind.member;
          }

          @Override
          public boolean canAccessPage(String pageId) {
            return pageId.startsWith("admin/");
          }
        };

    assertThat(admin.canAccessPage("admin/users")).isTrue();
    assertThat(admin.canAccessPage("conversations")).isFalse();
  }
}
