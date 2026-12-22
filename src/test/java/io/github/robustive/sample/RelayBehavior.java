package io.github.robustive.sample;

import io.github.robustive.Actor;
import io.github.robustive.Context;
import io.github.robustive.RawValues;
import io.github.robustive.ScenarioDelegate;
import io.github.robustive.SceneNotFound;
import io.github.robustive.Usecase;
import io.github.robustive.sample.RelayUsecase.Relay;
import java.util.Objects;
import java.util.Optional;

/**
 * 試験の見本: 値を確かめて返す（sample.relay）。basics と alternatives に、同じ名前のシーン「システムは値を確かめる」がある（D-37）。
 * 雛形の形（{@code <Usecase>Delegate} と {@code <Usecase>Behavior}）は、シーンの名前がシナリオの全体で 1 つの前提（D-51）なので、
 * この形は書けない。ライブラリが、シーンをコースと名前の組で指すことを確かめるため、枠と手書きを分けずに、1 つで書いた（仕組みの試験の
 * ためだけ。{@link CountdownBehavior} と同じ流儀）。権限は、委譲の既定（だれでも可）。
 *
 * <p>入口は、コースと名前の組で振り分ける。{@code value} が整数でなければ、値の誤りのゴール（400）を返す（形が悪いとき。権限を確かめずに、
 * そこで終わる）。basics のシーンは、負の数を受けると、符号を変えて、alternatives の同じ名前のシーンへ進む。どちらのコースも、確かめた
 * シーンを、流しているアクターと一緒に口へ知らせる。権限で断られたときの行き先は、basics だけ（0 を返すゴール）。alternatives は
 * {@code null}（行き先なし）。
 */
public final class RelayBehavior implements ScenarioDelegate<Relay, ResponseDirective> {
  private static final String DOMAIN = Relay.FACTORY.domain();
  private static final String USECASE = Relay.FACTORY.usecase();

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

  public RelayBehavior(Deps deps) {
    this.deps = Objects.requireNonNull(deps, "deps");
  }

  /** シーンの型で振り分ける（名前だけで引かない） */
  @Override
  public Context<Relay, ResponseDirective> next(Context<Relay, ResponseDirective> to, Actor actor) {
    return switch (to.scene()) {
      case Relay.Basics.システムは値を確かめる s -> {
        deps.audit().checked(actor, s);
        if (s.value() < 0) {
          yield Context.just(new Relay.Alternatives.システムは値を確かめる(-s.value()));
        }
        yield Context.just(new Relay.Goals.システムは値を返す(s.value()));
      }
      case Relay.Alternatives.システムは値を確かめる s -> {
        deps.audit().checked(actor, s);
        yield Context.just(new Relay.Goals.システムは直した値を返す(s.value()));
      }
      case Relay.Goals g ->
          throw new IllegalStateException("goals は流さない: " + Usecase.pathOf(DOMAIN, USECASE, g));
    };
  }

  /** 入口: コースと、シーンの名前の、両方で引く。無い組（goals、知らないコース、入口の無い名前）は、無いシーン */
  @Override
  public Context<Relay, ResponseDirective> validateEntry(
      Actor actor, String course, String sceneName, RawValues raw) throws Exception {
    return switch (course + "." + sceneName) {
      case "basics.システムは値を確かめる" ->
          valueOf(raw)
              .<Context<Relay, ResponseDirective>>map(
                  value -> Context.just(new Relay.Basics.システムは値を確かめる(value)))
              .orElseGet(RelayBehavior::badValue);
      case "alternatives.システムは値を確かめる" ->
          valueOf(raw)
              .<Context<Relay, ResponseDirective>>map(
                  value -> Context.just(new Relay.Alternatives.システムは値を確かめる(value)))
              .orElseGet(RelayBehavior::badValue);
      default -> throw new SceneNotFound(Usecase.entryPathOf(DOMAIN, USECASE, course, sceneName));
    };
  }

  /** 権限で断られたとき: basics は、0 を返すゴール。ほか（alternatives を含む）は、行き先なし（{@code null}） */
  @Override
  public Context<Relay, ResponseDirective> unauthorized(
      Actor actor, String course, String sceneName) {
    return switch (course + "." + sceneName) {
      case "basics.システムは値を確かめる" -> Context.just(new Relay.Goals.システムは値を返す(0));
      default -> null;
    };
  }

  /** 入口の値: 整数の数で、long に収まるなら、その値 */
  private static Optional<Long> valueOf(RawValues raw) {
    return raw.integer("value");
  }

  /** 値の形が悪いときのゴール（400） */
  private static Context<Relay, ResponseDirective> badValue() {
    return Context.withDirective(
        new Relay.Goals.値が整数でない場合_システムは値の誤りを伝える(), new ResponseDirective.responseWith(400));
  }
}
