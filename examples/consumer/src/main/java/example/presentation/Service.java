package example.presentation;

import example.domain.usecases.R;
import example.domain.usecases.ResponseDirective;
import io.github.robustive.Actor;
import io.github.robustive.DelegateMap;
import io.github.robustive.FailureReason;
import io.github.robustive.InteractResult;
import io.github.robustive.RawValues;
import io.github.robustive.Scenes;
import io.github.robustive.Usecase;
import java.util.Objects;

/**
 * 利用側の見本: 要求ごとのサービス（プロダクトが書く所。Robustive-ts を使うプロダクトの {@code service.ts} と同じ流れ）。アクターを持ち、
 * 振る舞いの置き場から振る舞いを引いて渡し、流す。
 */
public final class Service {

  /**
   * HTTP の層に返すものの見本。
   *
   * @param status 状態の番号
   * @param result 流した結果。ユースケースが見つからなかったとき（404）は {@code null}
   */
  public record Response(int status, InteractResult<?, ResponseDirective> result) {

    /** ユースケースが見つからない */
    static Response notFound() {
      return new Response(404, null);
    }

    /** 流した結果から、状態の番号を決める（指示があれば、その番号。失敗は、種類ごと） */
    static Response of(InteractResult<?, ResponseDirective> result) {
      int status =
          switch (result) {
            case InteractResult.Success<?, ResponseDirective> success ->
                success.lastSceneContext().directive()
                        instanceof ResponseDirective.responseWith(long statusCode)
                    ? Math.toIntExact(statusCode)
                    : 200;
            case InteractResult.Failure<?, ResponseDirective> failure ->
                switch (failure.reason()) {
                  case FailureReason.NotAuthorized r -> 401;
                  case FailureReason.NoSuchScene r -> 404;
                  case FailureReason.NotRunHere r -> 500;
                  case FailureReason.NotImplementedYet r -> 500;
                  case FailureReason.BehaviorThrew r -> 500;
                  case FailureReason.StepLimitExceeded r -> 500;
                };
          };
      return new Response(status, result);
    }
  }

  private final DelegateMap delegateMap;
  private final Actor actor;

  public Service(DelegateMap delegateMap, Actor actor) {
    this.delegateMap = Objects.requireNonNull(delegateMap, "delegateMap");
    this.actor = Objects.requireNonNull(actor, "actor");
  }

  /** 振る舞いを置き場から引いて渡し、流す */
  public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
    return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
  }

  /**
   * 外から来た名前と生の値で始める（HTTP の層の形）。{@code R.FACTORIES} で引き、見つからなければ 404（フロントの中だけのユースケースと、
   * 定義に無い名前は、同じく見つからない）。見つかれば {@link #trigger} で流す（返る {@code Usecase<?, ResponseDirective>} を、キャスト無しで
   * 渡せる）
   */
  public Response handle(
      String domain, String usecase, String course, String sceneName, RawValues raw) {
    return R.FACTORIES
        .usecaseFrom(domain, usecase, course, sceneName, raw)
        .map(found -> Response.of(trigger(found)))
        .orElseGet(Response::notFound);
  }
}
