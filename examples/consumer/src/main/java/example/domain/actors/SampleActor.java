package example.domain.actors;

import example.domain.models.AccountId;
import io.github.robustive.Actor;

/**
 * 利用側の見本: プロダクトのアクター（手で書く所）。種別（生成物の形の {@link ActorKind}）を返す。始めてよいかは、ユースケースごとの、
 * 始めてよいかを確かめる関数（{@code <Usecase>Authorizer}。{@code FACTORY} が持つ）が、種別で引く
 */
public sealed interface SampleActor extends Actor {

  @Override
  ActorKind kind();

  /** 名義（会員の id）を持つアクター。シーンの本体が、これから名義を取る */
  sealed interface AccountHolder extends SampleActor {
    AccountId accountId();
  }

  /** サインインしていない人。表が断り、権限で断られたときの行き先が、サインインを求める */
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

  /** 名義は持つが、表が、会話の一覧を許していない人。権限で断られたときの行き先は無い（権限なしの失敗で終える） */
  record Guest(AccountId accountId) implements AccountHolder {
    @Override
    public ActorKind kind() {
      return ActorKind.guest;
    }
  }
}
