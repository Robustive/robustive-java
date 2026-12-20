package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.robustive.sample.CountdownUsecase.Countdown;
import io.github.robustive.sample.ListConversationsUsecase.ListConversations;
import io.github.robustive.sample.ResponseDirective;
import org.junit.jupiter.api.Test;

class ScenesTest {

  private record 印の無いシーン() implements Scenes {}

  private record 印が2つのシーン() implements Scenes.Basic, Scenes.Goal {}

  @Test
  void シーンの名前は_定義の日本語のまま() {
    assertThat(Scenes.nameOf(new ListConversations.Basics.ユーザは会話の一覧を開く()))
        .isEqualTo("ユーザは会話の一覧を開く");
  }

  @Test
  void コースは_印から決まる() {
    assertThat(Scenes.courseOf(new Countdown.Basics.システムは数を減らす(1))).isEqualTo(Course.basics);
    assertThat(Scenes.courseOf(new Countdown.Alternatives.不吉な数の場合_システムは数えるのをやめる(13)))
        .isEqualTo(Course.alternatives);
    assertThat(Scenes.courseOf(new Countdown.Goals.システムは数え終わったことを伝える())).isEqualTo(Course.goals);
  }

  @Test
  void 印が1つでないシーンは_生成の誤り() {
    assertThatThrownBy(() -> Scenes.courseOf(new 印の無いシーン()))
        .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> Scenes.courseOf(new 印が2つのシーン()))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void コースの名前から引く() {
    assertThat(Course.fromName("basics")).contains(Course.basics);
    assertThat(Course.fromName("goals")).contains(Course.goals);
    assertThat(Course.fromName("Basics")).isEmpty();
    assertThat(Course.fromName("endpoints")).isEmpty();
  }

  @Test
  void 場所の名前() {
    assertThat(
            Usecase.pathOf(
                "messaging", "listConversations", new ListConversations.Basics.ユーザは会話の一覧を開く()))
        .isEqualTo("messaging.listConversations.basics.ユーザは会話の一覧を開く");
    assertThat(Usecase.pathOf("sample", "countdown", new Countdown.Goals.システムは数え終わったことを伝える()))
        .isEqualTo("sample.countdown.goals.システムは数え終わったことを伝える");
    assertThat(Usecase.entryPathOf("messaging", "listConversations", "basics", "x"))
        .isEqualTo("messaging.listConversations.endpoints.basics.x");
  }

  @Test
  void コンテキストは_ゴールか指示で止まる() {
    Context<Countdown, ResponseDirective> basic = Context.just(new Countdown.Basics.システムは数を減らす(1));
    Context<Countdown, ResponseDirective> goal =
        Context.just(new Countdown.Goals.システムは数え終わったことを伝える());
    Context<Countdown, ResponseDirective> directed =
        Context.withDirective(
            new Countdown.Basics.システムは数を減らす(1), new ResponseDirective.responseWith(400));

    assertThat(basic.isTerminal()).isFalse();
    assertThat(basic.hasDirective()).isFalse();
    assertThat(goal.isTerminal()).isTrue();
    assertThat(directed.isTerminal()).isTrue();
    assertThat(directed.hasDirective()).isTrue();
    assertThat(directed.sceneName()).isEqualTo("システムは数を減らす");
    assertThatThrownBy(() -> Context.withDirective(new Countdown.Basics.システムは数を減らす(1), null))
        .isInstanceOf(NullPointerException.class);
  }
}
