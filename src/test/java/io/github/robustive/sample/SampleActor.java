package io.github.robustive.sample;

import io.github.robustive.Actor;

/**
 * 試験の見本: 見本のアクター。種別（{@link SampleActorKind}）を返す。権限の表は、{@code FACTORY} が {@code UsecaseFactory.of} に渡す、見本の確かめる関数
 * （{@code io.github.robustive.sample.SampleAuthorizer}）が、種別で引く
 */
public sealed interface SampleActor extends Actor {

  @Override
  SampleActorKind kind();

  /** 名義（会員の id）を持つアクター。入口が、これから名義を足して、始めのシーンを作る */
  sealed interface AccountHolder extends SampleActor {
    AccountId accountId();
  }

  /** サインインしていない人。名義が無いので、入口が、サインインを求める */
  record Nobody() implements SampleActor {
    @Override
    public SampleActorKind kind() {
      return SampleActorKind.NOBODY;
    }
  }

  /** サインインした人。表が、会話の一覧を許している */
  record SignedIn(AccountId accountId) implements AccountHolder {
    @Override
    public SampleActorKind kind() {
      return SampleActorKind.MEMBER;
    }
  }

  /** 名義は持つ（入口は、始めのシーンを作れる）が、表が、会話の一覧を許していない人 */
  record Guest(AccountId accountId) implements AccountHolder {
    @Override
    public SampleActorKind kind() {
      return SampleActorKind.GUEST;
    }
  }
}
