package io.github.robustive;

import java.util.Objects;

/**
 * アクターが、このユースケースを、このシーンから始められない（Robustive-ts の {@code ActorNotAuthorizedToInteractIn}）。{@link
 * Usecase#progress} が、権限が無く、委譲の {@link ScenarioDelegate#unauthorized} が goal を返さなかったときに投げる。
 *
 * <p>{@link Usecase#interactedBy} は、これを投げない（失敗の結果 {@link FailureReason.NotAuthorized} を返す）。
 */
public final class ActorNotAuthorized extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private final transient Actor actor;
  private final String domain;
  private final String usecase;

  ActorNotAuthorized(Actor actor, String domain, String usecase) {
    super("アクター（種別 " + actor.kind() + "）は、" + domain + "." + usecase + " を始められない");
    this.actor = actor;
    this.domain = Objects.requireNonNull(domain, "domain");
    this.usecase = Objects.requireNonNull(usecase, "usecase");
  }

  /** 断られたアクター */
  public Actor actor() {
    return actor;
  }

  /** ドメインの名前 */
  public String domain() {
    return domain;
  }

  /** ユースケースの名前 */
  public String usecase() {
    return usecase;
  }
}
