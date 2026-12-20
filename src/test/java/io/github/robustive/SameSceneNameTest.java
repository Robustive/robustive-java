package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.R;
import io.github.robustive.sample.RelayBehavior;
import io.github.robustive.sample.RelayUsecase.Relay;
import io.github.robustive.sample.ResponseDirective;
import io.github.robustive.sample.SampleActor;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

/**
 * コースをまたいで、同じ名前のシーンを置ける（D-37）。シーンは、コースと名前の組で指し、入口（{@code usecaseFrom}）と流れで、取り違えない。
 * 見本は sample.relay（basics と alternatives に「システムは値を確かめる」）
 */
class SameSceneNameTest {

  private static final String SAME = "システムは値を確かめる";
  private static final SampleActor.SignedIn ME = new SampleActor.SignedIn(new AccountId("a-1"));

  private static RawValues value(long value) {
    return RawValues.of(Map.of("value", value));
  }

  @Test
  void 同じ名前の_別のシーンの型で_コースが違う() {
    Scenes basics = new Relay.Basics.システムは値を確かめる(3);
    Scenes alternatives = new Relay.Alternatives.システムは値を確かめる(3);

    assertThat(Scenes.nameOf(basics)).isEqualTo(SAME).isEqualTo(Scenes.nameOf(alternatives));
    assertThat(Scenes.courseOf(basics)).isEqualTo(Course.basics);
    assertThat(Scenes.courseOf(alternatives)).isEqualTo(Course.alternatives);
    assertThat(basics).isNotEqualTo(alternatives);
    assertThat(Usecase.pathOf("sample", "relay", basics)).isEqualTo("sample.relay.basics." + SAME);
    assertThat(Usecase.pathOf("sample", "relay", alternatives))
        .isEqualTo("sample.relay.alternatives." + SAME);
  }

  @Test
  void シーンと同じ名前のstaticなメソッドも_コースごとに別のシーンから始める() {
    var fromBasics = R.Sample.Relay.Basics.システムは値を確かめる(3);
    var fromAlternatives = R.Sample.Relay.Alternatives.システムは値を確かめる(3);

    assertThat(fromBasics.course()).isEqualTo("basics");
    assertThat(fromAlternatives.course()).isEqualTo("alternatives");
    assertThat(fromBasics.scene()).isEqualTo(SAME).isEqualTo(fromAlternatives.scene());
    assertThat(fromBasics.currentContext().scene()).isEqualTo(new Relay.Basics.システムは値を確かめる(3));
    assertThat(fromAlternatives.currentContext().scene())
        .isEqualTo(new Relay.Alternatives.システムは値を確かめる(3));
  }

  @Test
  void 流れでは_basicsから_alternativesの同じ名前のシーンへ進み_取り違えない() {
    var result = Relay.Basics.システムは値を確かめる(-3).set(new RelayBehavior()).interactedBy(ME);

    assertThat(result.performedScenario())
        .extracting(Context::scene)
        .containsExactly(
            new Relay.Basics.システムは値を確かめる(-3),
            new Relay.Alternatives.システムは値を確かめる(3),
            new Relay.Goals.システムは直した値を返す(3));
    assertThat(result.performedScenario())
        .extracting(Context::course)
        .containsExactly(Course.basics, Course.alternatives, Course.goals);
  }

  @Test
  void 入口では_コースと名前の組で_始めのシーンが決まる() {
    var fromBasics =
        Relay.FACTORY
            .usecaseFrom("basics", SAME, value(3))
            .set(new RelayBehavior())
            .interactedBy(ME);
    var fromAlternatives =
        Relay.FACTORY
            .usecaseFrom("alternatives", SAME, value(3))
            .set(new RelayBehavior())
            .interactedBy(ME);

    assertThat(fromBasics.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new Relay.Basics.システムは値を確かめる(3), new Relay.Goals.システムは値を返す(3));
    assertThat(fromAlternatives.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new Relay.Alternatives.システムは値を確かめる(3), new Relay.Goals.システムは直した値を返す(3));
  }

  @Test
  void 一覧から外の名前で引いても_コースで取り違えない_無いコースはシーンが無い() {
    var delegateMap = DelegateMap.builder().put(Relay.FACTORY, RelayBehavior::new).build();

    InteractResult<?, ResponseDirective> fromAlternatives =
        trigger(
            R.FACTORIES
                .usecaseFrom("sample", "relay", "alternatives", SAME, value(5))
                .orElseThrow(),
            delegateMap);
    InteractResult<?, ResponseDirective> fromGoals =
        trigger(
            R.FACTORIES.usecaseFrom("sample", "relay", "goals", SAME, value(5)).orElseThrow(),
            delegateMap);

    assertThat(fromAlternatives.performedScenario().getFirst().scene())
        .isEqualTo(new Relay.Alternatives.システムは値を確かめる(5));
    assertThat(((InteractResult.Failure<?, ?>) fromGoals).reason())
        .isInstanceOf(FailureReason.NoSuchScene.class);
  }

  @Test
  void 権限の確かめにも_コースの名前が渡る() {
    List<String> asked = new CopyOnWriteArrayList<>();
    var factory =
        UsecaseFactory.<Relay, ResponseDirective>of(
            "sample",
            "relay",
            (actor, course, sceneName) -> {
              asked.add(course + "/" + sceneName);
              return true;
            });

    factory.create(new Relay.Basics.システムは値を確かめる(1)).set(new RelayBehavior()).interactedBy(ME);
    factory.create(new Relay.Alternatives.システムは値を確かめる(1)).set(new RelayBehavior()).interactedBy(ME);
    factory.usecaseFrom("alternatives", SAME, value(1)).set(new RelayBehavior()).interactedBy(ME);

    assertThat(asked)
        .containsExactly("basics/" + SAME, "alternatives/" + SAME, "alternatives/" + SAME);
  }

  private static <S extends Scenes, D> InteractResult<S, D> trigger(
      Usecase<S, D> usecase, DelegateMap delegateMap) {
    return usecase.set(delegateMap.get(usecase)).interactedBy(ME);
  }
}
