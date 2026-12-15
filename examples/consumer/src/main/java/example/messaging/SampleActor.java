package example.messaging;

import io.github.robustive.Actor;
import io.github.robustive.Usecase;

/** 利用側の見本: 見本のアクター（だれでもない人と、サインインした人）。権限の表は、見本の中の決め打ち */
public sealed interface SampleActor extends Actor {

  /** サインインしていない人。どのユースケースも、始められない */
  record Nobody() implements SampleActor {
    @Override
    public boolean isAuthorizedTo(Usecase usecase) {
      return false;
    }
  }

  /** サインインした人。どのユースケースも、始められる */
  record SignedIn(AccountId accountId) implements SampleActor {
    @Override
    public boolean isAuthorizedTo(Usecase usecase) {
      return true;
    }
  }

  /** 権限の表は通すが、サインインしていない人（入口の、二重の備えを試す） */
  record Guest() implements SampleActor {
    @Override
    public boolean isAuthorizedTo(Usecase usecase) {
      return true;
    }
  }
}
