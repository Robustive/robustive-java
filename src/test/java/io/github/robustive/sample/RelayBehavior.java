package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.sample.RelayDelegate.Alternatives;
import io.github.robustive.sample.RelayDelegate.Basics;
import io.github.robustive.sample.RelayDelegate.Endpoints;
import io.github.robustive.sample.RelayDelegate.Unauthorized;
import io.github.robustive.sample.RelayUsecase.Relay;

/**
 * 試験の見本（手書きの所）: 値を確かめて返す。何も継がない。basics と alternatives に、同じ名前のシーン「システムは値を確かめる」があり、
 * コースごとの欄に、同じ名前のメソッドを書く（ぶつからない）。どちらのコースも、確かめた値を、助け（{@link #audited}）から、アクターと
 * 一緒に口へ知らせる。権限が無いときの行き先は、basics だけ書き（0 を返すゴール）、alternatives は書かない（既定の {@code null}）
 */
public final class RelayBehavior {

  /** 確かめた値を知らせる口（試験では、記録する） */
  public interface Audit {
    void checked(Actor actor, Relay scene);
  }

  /** 口の束 */
  public record Deps(Audit audit) {}

  private final Deps deps;
  private final Actor actor;

  public RelayBehavior(Deps deps, Actor actor) {
    this.deps = deps;
    this.actor = actor;
  }

  public final Endpoints endpoints =
      new Endpoints(
          new Endpoints.Basics() {
            @Override
            public Context<Relay, ResponseDirective> システムは値を確かめる(RawValues raw) {
              return Context.just(new Relay.Basics.システムは値を確かめる(valueOf(raw)));
            }
          },
          new Endpoints.Alternatives() {
            @Override
            public Context<Relay, ResponseDirective> システムは値を確かめる(RawValues raw) {
              return Context.just(new Relay.Alternatives.システムは値を確かめる(valueOf(raw)));
            }
          });

  public final Unauthorized unauthorized =
      new Unauthorized(
          new Unauthorized.Basics() {
            @Override
            public Context<Relay, ResponseDirective> システムは値を確かめる() {
              return Context.just(new Relay.Goals.システムは値を返す(0));
            }
          },
          new Unauthorized.Alternatives() {});

  /** basics のシーン: 負の数を受けると、符号を変えて、alternatives の同じ名前のシーンへ進む */
  public final Basics basics =
      new Basics() {
        @Override
        public Context<Relay, ResponseDirective> システムは値を確かめる(long value) {
          audited(new Relay.Basics.システムは値を確かめる(value));
          if (value < 0) {
            return Context.just(new Relay.Alternatives.システムは値を確かめる(-value));
          }
          return Context.just(new Relay.Goals.システムは値を返す(value));
        }
      };

  /** alternatives のシーン: 直した値を返す */
  public final Alternatives alternatives =
      new Alternatives() {
        @Override
        public Context<Relay, ResponseDirective> システムは値を確かめる(long value) {
          audited(new Relay.Alternatives.システムは値を確かめる(value));
          return Context.just(new Relay.Goals.システムは直した値を返す(value));
        }
      };

  /** 助け: 確かめたシーンを、流しているアクターと一緒に知らせる */
  private void audited(Relay scene) {
    deps.audit().checked(actor, scene);
  }

  private static long valueOf(RawValues raw) {
    return raw.integer("value").orElseThrow(() -> new IllegalArgumentException("value は整数"));
  }
}
