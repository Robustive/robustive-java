package io.github.robustive.sample;

import io.github.robustive.Actor;

/**
 * 試験の見本: プロダクトのアクター（手で書く所）。種別（生成物の形の {@link ActorKind}）を返す。始めてよいかは、ユースケースごとの、
 * 始めてよいかを確かめる関数（{@code <Usecase>Authorizer}。{@code FACTORY} が持つ）が、種別で引く
 */
public sealed interface SampleActor extends Actor {

  @Override
  ActorKind kind();

  /** 名義（会員の id）を持つアクター。入口が、これから名義を足して、始めのシーンを作る */
  sealed interface AccountHolder extends SampleActor {
    AccountId accountId();
  }

  /** サインインしていない人。名義が無いので、入口が、サインインを求める */
  record Nobody() implements SampleActor {
    @Override
    public ActorKind kind() {
      return ActorKind.nobody;
    }
  }

  /** サインインした人。表が、会話の一覧を許している */
  record SignedIn(AccountId accountId) implements AccountHolder {
    @Override
    public ActorKind kind() {
      return ActorKind.member;
    }
  }

  /** 名義は持つ（入口は、始めのシーンを作れる）が、表が、会話の一覧を許していない人 */
  record Guest(AccountId accountId) implements AccountHolder {
    @Override
    public ActorKind kind() {
      return ActorKind.guest;
    }
  }
}
