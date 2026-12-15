package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class NotImplementedYetTest {

  private static final String WHERE = "messaging.listConversations.basics.システムは参加している会話の一覧を取得する";

  @Test
  void 文は_NotImplementedYetと場所() {
    assertThat(new NotImplementedYet(WHERE).getMessage()).isEqualTo("NotImplementedYet: " + WHERE);
  }

  @Test
  void 場所は_受け取った文字のまま() {
    assertThat(new NotImplementedYet(WHERE).where()).isEqualTo(WHERE);
  }

  @Test
  void 場所の文字の形は_確かめない() {
    var odd = new NotImplementedYet("messaging.listConversations/形の違う場所");

    assertThat(odd.where()).isEqualTo("messaging.listConversations/形の違う場所");
    assertThat(odd.getMessage()).isEqualTo("NotImplementedYet: messaging.listConversations/形の違う場所");
    assertThat(new NotImplementedYet("").getMessage()).isEqualTo("NotImplementedYet: ");
  }

  @Test
  void 場所はnullにできない() {
    assertThatThrownBy(() -> new NotImplementedYet(null)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void 実行時の例外() {
    assertThat(new NotImplementedYet(WHERE)).isInstanceOf(RuntimeException.class);
  }
}
