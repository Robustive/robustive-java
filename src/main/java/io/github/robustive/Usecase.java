package io.github.robustive;

import java.util.Objects;

/**
 * ユースケースの名前（ドメインと、ユースケース）。TypeScript の robustive-ts の {@code Scenario} の {@code domain} と {@code
 * usecase} に当たる。生成したユースケースの sealed interface が、定数（{@code USECASE}）で持つ。
 *
 * @param domain ドメインの名前（定義の {@code R} の鍵のまま）
 * @param name ユースケースの名前（定義の {@code R} の鍵のまま）
 */
public record Usecase(String domain, String name) {

  public Usecase {
    Objects.requireNonNull(domain, "domain");
    Objects.requireNonNull(name, "name");
    if (domain.isEmpty() || name.isEmpty()) {
      throw new IllegalArgumentException("ドメインと、ユースケースの名前は、空にできない");
    }
  }

  /**
   * シーンの場所の名前（{@code ドメイン.ユースケース.コース.シーン}）。誤りの文と、ログに使う。TypeScript の {@code
   * SystemErrorCode.sceneNotFound} の {@code scene} と同じ形。
   */
  public String pathOf(Scene scene) {
    return this + "." + Scene.courseOf(scene).name() + "." + Scene.nameOf(scene);
  }

  /**
   * 入口の場所の名前（{@code ドメイン.ユースケース.endpoints.コース.シーン}）。TypeScript の {@code BackendScenarioDelegate} が、
   * 入口が無いときに作る名前と同じ形。コースとシーンの名前は、外から来たまま（確かめていない）。
   */
  public String entryPathOf(String course, String sceneName) {
    return this + ".endpoints." + course + "." + sceneName;
  }

  /** {@code ドメイン.ユースケース} */
  @Override
  public String toString() {
    return domain + "." + name;
  }
}
