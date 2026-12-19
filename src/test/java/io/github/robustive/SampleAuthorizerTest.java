package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.SampleActor;
import io.github.robustive.sample.SampleActorKind;
import io.github.robustive.sample.SampleAuthorizer;
import org.junit.jupiter.api.Test;

/** 試験の見本の {@link SampleAuthorizer}: アクターの種別（{@link Actor#kind()}）を読んで答える */
class SampleAuthorizerTest {

  private static final AccountId ME = new AccountId("account-1");
  private final SampleAuthorizer authorizer = new SampleAuthorizer();

  /** 見本の外の種別 */
  private enum Other {
    MEMBER
  }

  @Test
  void 種別ごとの答え() {
    assertThat(authorizer.canAuthorize(new SampleActor.SignedIn(ME), "basics", "x")).isTrue();
    assertThat(authorizer.canAuthorize(new SampleActor.Nobody(), "basics", "x")).isFalse();
    assertThat(authorizer.canAuthorize(new SampleActor.Guest(ME), "basics", "x")).isFalse();
  }

  @Test
  void 種別を_狭めた型で読める() {
    SampleActorKind kind = new SampleActor.SignedIn(ME).kind();
    assertThat(kind).isEqualTo(SampleActorKind.MEMBER);
  }

  @Test
  void 知らないenumと_nullの種別は_断る() {
    // 名前が同じでも、見本の enum でなければ断る
    Actor other = () -> Other.MEMBER;
    Actor unknown = () -> null;

    assertThat(authorizer.canAuthorize(other, "basics", "x")).isFalse();
    assertThat(authorizer.canAuthorize(unknown, "basics", "x")).isFalse();
  }
}
