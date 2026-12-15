package io.github.robustive.sample;

import io.github.robustive.Scenario;

/** 試験の見本: 振る舞いを、{@link Scenario} を継いだクラスが持つ形（コンストラクタで委譲を渡す。Robustive-ts の README の形） */
public class CountdownScenario extends Scenario<Countdown, ResponseDirective> {

  public CountdownScenario(String domain, String usecase, String id, CountdownBehavior behavior) {
    super(domain, usecase, id);
    setDelegate(behavior);
  }
}
