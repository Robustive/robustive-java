package example.messaging;

import io.github.robustive.Actor;

/**
 * 利用側の見本: 見本のアクター（だれでもない人と、サインインした人）。権限の表は、{@code R} が {@code register} に渡す、見本の確かめる関数
 * （{@code example.SampleAuthorizer}）
 */
public sealed interface SampleActor extends Actor {

  /** サインインしていない人。どのユースケースも、始められない */
  record Nobody() implements SampleActor {}

  /** サインインした人。どのユースケースも、始められる */
  record SignedIn(AccountId accountId) implements SampleActor {}

  /** 権限の表は通すが、サインインしていない人（入口の、二重の備えを試す） */
  record Guest() implements SampleActor {}
}
