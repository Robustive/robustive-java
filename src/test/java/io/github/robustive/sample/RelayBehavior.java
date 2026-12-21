package io.github.robustive.sample;

import static io.github.robustive.sample.RelayDelegate.just;
import static io.github.robustive.sample.RelayDelegate.withStatus;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.sample.RelayDelegate.Alternatives;
import io.github.robustive.sample.RelayDelegate.Basics;
import io.github.robustive.sample.RelayDelegate.Endpoints;
import io.github.robustive.sample.RelayDelegate.Endpoints.Basics.入口の値_システムは値を確かめる;
import io.github.robustive.sample.RelayDelegate.Unauthorized;
import io.github.robustive.sample.RelayUsecase.Relay;
import java.util.Objects;
import java.util.Optional;

/**
 * 値を確かめて返す（sample.relay）の、バックエンドの振る舞い（手で書く所。骨組みから書き始める）。
 * 口の束とアクターを受けて作る。欄（{@code endpoints}、{@code unauthorized}、{@code basics}、{@code alternatives}）の中に、
 * シーンの処理を書く。
 *
 * <p>注意: 欄の初期化は、コンストラクタの本体より先に走る。{@code deps} と {@code actor} は、メソッドの中で使う
 * （欄の初期化の式の中で、じかに読むと null）。
 *
 * <p>試験の見本: basics と alternatives に、同じ名前のシーン「システムは値を確かめる」があり、コースごとの欄に、同じ名前のメソッドを書く
 * （ぶつからない）。入口の値の読み手も、コースごとに同じ名前（{@code Endpoints.Basics.入口の値_システムは値を確かめる} と {@code
 * Endpoints.Alternatives.入口の値_システムは値を確かめる}）。読み込めるのは 1 つだけなので、2 つめは、パッケージつきの名前で書く。
 * どちらのコースも、確かめた値を、助け（{@link #audited}）から、アクターと一緒に口へ知らせる。権限で断られたときの行き先は、basics
 * だけ書き（0 を返すゴール）、alternatives は書かない（既定の {@code null}）。
 *
 * <p>入口は、来た値の形のチェックだけ（アクターも {@code deps} も使わない）。{@code value} が整数でなければ、値の誤りのゴール（400）を
 * 返す（形が悪いとき。権限を確かめずに、そこで終わる）。
 */
public final class RelayBehavior {

  /** 確かめた値を知らせる口（試験では、記録する） */
  public interface Audit {
    void checked(Actor actor, Relay scene);
  }

  /** この振る舞いが使う口 */
  public record Deps(Audit audit) {
    public Deps {
      Objects.requireNonNull(audit, "audit");
    }
  }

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
            public Context<Relay, ResponseDirective> システムは値を確かめる(入口の値_システムは値を確かめる raw) {
              Optional<Long> value = raw.value();
              if (value.isEmpty()) {
                return withStatus(new Relay.Goals.値が整数でない場合_システムは値の誤りを伝える(), 400);
              }
              return just(new Relay.Basics.システムは値を確かめる(value.get()));
            }
          },
          new Endpoints.Alternatives() {
            @Override
            public Context<Relay, ResponseDirective> システムは値を確かめる(
                io.github.robustive.sample.RelayDelegate.Endpoints.Alternatives.入口の値_システムは値を確かめる
                    raw) {
              Optional<Long> value = raw.value();
              if (value.isEmpty()) {
                return withStatus(new Relay.Goals.値が整数でない場合_システムは値の誤りを伝える(), 400);
              }
              return just(new Relay.Alternatives.システムは値を確かめる(value.get()));
            }
          });

  public final Unauthorized unauthorized =
      new Unauthorized(
          new Unauthorized.Basics() {
            @Override
            public Context<Relay, ResponseDirective> システムは値を確かめる() {
              return just(new Relay.Goals.システムは値を返す(0));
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
            return just(new Relay.Alternatives.システムは値を確かめる(-value));
          }
          return just(new Relay.Goals.システムは値を返す(value));
        }
      };

  /** alternatives のシーン: 直した値を返す */
  public final Alternatives alternatives =
      new Alternatives() {
        @Override
        public Context<Relay, ResponseDirective> システムは値を確かめる(long value) {
          audited(new Relay.Alternatives.システムは値を確かめる(value));
          return just(new Relay.Goals.システムは直した値を返す(value));
        }
      };

  /** 助け: 確かめたシーンを、流しているアクターと一緒に知らせる */
  private void audited(Relay scene) {
    deps.audit().checked(actor, scene);
  }
}
