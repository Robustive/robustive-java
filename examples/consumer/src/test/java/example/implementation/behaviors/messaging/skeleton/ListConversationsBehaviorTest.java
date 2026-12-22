package example.implementation.behaviors.messaging.skeleton;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import example.implementation.behaviors.messaging.skeleton.ListConversationsDelegate.Endpoints;
import io.github.robustive.NotImplementedYet;
import io.github.robustive.RawValues;
import org.junit.jupiter.api.Test;

/**
 * 会話の一覧を見る（messaging.listConversations）の振る舞いの試験（手で書く所。骨組みから書き始める）。
 * Spring なしで、偽物の口を渡して、入口から流す。
 *
 * <p>今は、振る舞いが、まだ書いていない（{@code NotImplementedYet}）ことだけを確かめる。振る舞いを書くと、この試験は落ちる。
 * そのときに、本物の試験に書き換える。
 *
 * <p>利用側の見本: 雛形が作る、試験の骨組みの形（骨組みのままの振る舞いと同じパッケージ。入口の値の読み手のコンストラクタは、
 * パッケージの中に見える）。
 */
class ListConversationsBehaviorTest {

  @Test
  void まだ書いていない() {
    var behavior = new ListConversationsBehavior(new ListConversationsBehavior.Deps(), null);
    var raw = new Endpoints.Basics.入口の値_システムは参加している会話の一覧を取得する(RawValues.empty());
    assertThatThrownBy(() -> behavior.endpoints.basics.システムは参加している会話の一覧を取得する(raw))
        .isInstanceOf(NotImplementedYet.class);
  }
}
