package io.github.robustive;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.robustive.sample.AccountId;
import io.github.robustive.sample.R;
import io.github.robustive.sample.RelayBehavior;
import io.github.robustive.sample.RelayDelegate;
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

  /** 知らせを捨てる口 */
  private static final RelayBehavior.Deps QUIET = new RelayBehavior.Deps((actor, scene) -> {});

  /** 道具が作る委譲に、手で書くクラスの作り方を渡す（{@code BehaviorDelegates} が作る形） */
  private static RelayDelegate relay() {
    return new RelayDelegate(actor -> new RelayBehavior(QUIET, actor));
  }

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
    var result = Relay.Basics.システムは値を確かめる(-3).set(relay()).interactedBy(ME);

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
        Relay.FACTORY.usecaseFrom("basics", SAME, value(3)).set(relay()).interactedBy(ME);
    var fromAlternatives =
        Relay.FACTORY.usecaseFrom("alternatives", SAME, value(3)).set(relay()).interactedBy(ME);

    assertThat(fromBasics.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new Relay.Basics.システムは値を確かめる(3), new Relay.Goals.システムは値を返す(3));
    assertThat(fromAlternatives.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new Relay.Alternatives.システムは値を確かめる(3), new Relay.Goals.システムは直した値を返す(3));
  }

  @Test
  void 一覧から外の名前で引いても_コースで取り違えない_無いコースはシーンが無い() {
    var delegateMap = DelegateMap.builder().put(Relay.FACTORY, SameSceneNameTest::relay).build();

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

    factory.create(new Relay.Basics.システムは値を確かめる(1)).set(relay()).interactedBy(ME);
    factory.create(new Relay.Alternatives.システムは値を確かめる(1)).set(relay()).interactedBy(ME);
    factory.usecaseFrom("alternatives", SAME, value(1)).set(relay()).interactedBy(ME);

    assertThat(asked)
        .containsExactly("basics/" + SAME, "alternatives/" + SAME, "alternatives/" + SAME);
  }

  @Test
  void 権限が無いときの行き先も_コースと名前の組で振り分け_書かなければ断る() {
    var refusing =
        UsecaseFactory.<Relay, ResponseDirective>of(
            "sample", "relay", (actor, course, sceneName) -> false);

    // 見本は、basics の行き先だけを書き（0 を返すゴール）、alternatives の行き先は書かない
    var fromBasics = refusing.create(new Relay.Basics.システムは値を確かめる(1)).set(relay()).interactedBy(ME);
    var fromAlternatives =
        refusing.create(new Relay.Alternatives.システムは値を確かめる(2)).set(relay()).interactedBy(ME);

    assertThat(((InteractResult.Success<?, ?>) fromBasics).unauthorized()).isTrue();
    assertThat(fromBasics.performedScenario())
        .extracting(Context::scene)
        .containsExactly(new Relay.Basics.システムは値を確かめる(1), new Relay.Goals.システムは値を返す(0));
    assertThat(((InteractResult.Failure<?, ?>) fromAlternatives).reason())
        .isInstanceOf(FailureReason.NotAuthorized.class);
  }

  @Test
  void 手で書くクラスは_アクターが同じあいだ_1つを使い回す() throws Exception {
    List<Actor> created = new CopyOnWriteArrayList<>();
    var delegate =
        new RelayDelegate(actor -> {
          created.add(actor);
          return new RelayBehavior(QUIET, actor);
        });

    var first = Relay.Basics.システムは値を確かめる(-3).set(delegate);
    first.progress(ME);
    first.interactedBy(ME);
    Relay.FACTORY.usecaseFrom("basics", SAME, value(4)).set(delegate).interactedBy(ME);

    assertThat(created).hasSize(1).first().isSameAs(ME);
  }

  @Test
  void 続きを別のアクターで流すと_手で書くクラスを作り直し_そのアクターで動く() throws Exception {
    var otherMe = new SampleActor.SignedIn(new AccountId("a-2"));
    List<Actor> created = new CopyOnWriteArrayList<>();
    List<String> audited = new CopyOnWriteArrayList<>();
    var delegate =
        new RelayDelegate(actor -> {
          created.add(actor);
          return new RelayBehavior(
              new RelayBehavior.Deps((who, scene) ->
                  audited.add(
                      (who == ME ? "A" : who == otherMe ? "B" : "?")
                          + ":"
                          + Scenes.courseOf(scene))),
              actor);
        });

    var usecase = Relay.Basics.システムは値を確かめる(-3).set(delegate);
    usecase.progress(ME);
    var result = usecase.interactedBy(otherMe);

    assertThat(result.performedScenario().getLast().scene())
        .isEqualTo(new Relay.Goals.システムは直した値を返す(3));
    assertThat(created).hasSize(2);
    assertThat(created.get(0)).isSameAs(ME);
    assertThat(created.get(1)).isSameAs(otherMe);
    assertThat(audited).containsExactly("A:basics", "B:alternatives");
  }

  @Test
  void 等しくても別のインスタンスのアクターなら_作り直す() throws Exception {
    var sameValue = new SampleActor.SignedIn(new AccountId("a-1"));
    List<Actor> created = new CopyOnWriteArrayList<>();
    var delegate =
        new RelayDelegate(actor -> {
          created.add(actor);
          return new RelayBehavior(QUIET, actor);
        });

    var usecase = Relay.Basics.システムは値を確かめる(-3).set(delegate);
    usecase.progress(ME);
    usecase.interactedBy(sameValue);

    assertThat(sameValue).isEqualTo(ME);
    assertThat(created).hasSize(2);
    assertThat(created.get(1)).isSameAs(sameValue);
  }

  private static <S extends Scenes, D> InteractResult<S, D> trigger(
      Usecase<S, D> usecase, DelegateMap delegateMap) {
    return usecase.set(delegateMap.get(usecase)).interactedBy(ME);
  }
}
