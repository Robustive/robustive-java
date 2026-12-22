package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.ActorKind;
import io.github.robustive.sample.CountdownAuthorizer;
import io.github.robustive.sample.ListConversationsAuthorizer;
import io.github.robustive.sample.RelayAuthorizer;
import io.github.robustive.sample.SampleActor;
import org.junit.jupiter.api.Test;

/**
 * 試験の見本の、ユースケースごとの始めてよいかを確かめる関数（生成物の形の {@code <Usecase>Authorizer}）: アクターの種別（{@link
 * Actor#kind()}）と、始めのコースとシーンの名前の組で答える
 */
class UsecaseAuthorizerTest {

  private static final AccountId ME = new AccountId("account-1");
  private static final String ENTRY = "システムは参加している会話の一覧を取得する";

  /** 見本の外の種別 */
  private enum Other {
    member
  }

  @Test
  void 種別ごとの答え() {
    assertThat(
            ListConversationsAuthorizer.canAuthorize(new SampleActor.SignedIn(ME), "basics", ENTRY))
        .isTrue();
    assertThat(ListConversationsAuthorizer.canAuthorize(new SampleActor.Nobody(), "basics", ENTRY))
        .isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(new SampleActor.Guest(ME), "basics", ENTRY))
        .isFalse();
  }

  @Test
  void 許すのは_並びにあるコースとシーンの組だけ() {
    var member = new SampleActor.SignedIn(ME);

    // 同じ名前でも、コースが違えば、別の組
    assertThat(ListConversationsAuthorizer.canAuthorize(member, "alternatives", ENTRY)).isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(member, "basics", "ユーザは会話の一覧を開く")).isTrue();
    // goals は、並びに書けない（雛形の表は、basics と alternatives だけ）
    assertThat(ListConversationsAuthorizer.canAuthorize(member, "goals", "システムは会話の一覧を表示する"))
        .isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(member, "basics", "x")).isFalse();
    assertThat(CountdownAuthorizer.canAuthorize(member, "basics", "システムは数を減らす")).isTrue();
    assertThat(CountdownAuthorizer.canAuthorize(member, "alternatives", "不吉な数の場合_システムは数えるのをやめる"))
        .isFalse();
    assertThat(RelayAuthorizer.canAuthorize(member, "basics", "システムは値を確かめる")).isTrue();
    assertThat(RelayAuthorizer.canAuthorize(member, "alternatives", "システムは値を確かめる")).isTrue();
    assertThat(RelayAuthorizer.canAuthorize(member, "goals", "システムは値を確かめる")).isFalse();
  }

  @Test
  void 種別を_狭めた型で読める() {
    ActorKind kind = new SampleActor.SignedIn(ME).kind();
    assertThat(kind).isEqualTo(ActorKind.member);
  }

  @Test
  void 知らないenumと_nullの種別は_断る() {
    // 名前が同じでも、見本の enum でなければ断る
    Actor other = () -> Other.member;
    Actor unknown = () -> null;

    assertThat(ListConversationsAuthorizer.canAuthorize(other, "basics", ENTRY)).isFalse();
    assertThat(ListConversationsAuthorizer.canAuthorize(unknown, "basics", ENTRY)).isFalse();
  }
}
