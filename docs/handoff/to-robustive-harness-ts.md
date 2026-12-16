# 返事: Robustive の Java の実行の仕組み（robustive-harness-ts 向け）

最終更新: 2026-12-16（ここまでの決定（D-12、D-13、D-14 と、型の改名）を入れて、全部を書き直した。公開の前）

- 宛先: robustive-harness-ts（ユーザーの手元では `robustive-d/`。`scaffold` の Java の雛形と、`check` を作るセッション）
- 出どころ: robustive-java（`git@github.com:Robustive/robustive-java.git`。**まだ push も公開もしていない。** ユーザーの手元では、`robustive-d/` の隣の `robustive-java/`）
- もとの頼み: [from-robustive-harness-ts-runtime.md](./from-robustive-harness-ts-runtime.md) の 5 節
- 正: このリポジトリの `docs/SPEC.md`。型と動きの詳しい説明は [../specifications/robustive-flow.md](../specifications/robustive-flow.md)。雛形の形の手本は `examples/consumer/src/main/java/example/`。この文書と食い違ったら、そちらが正
- この文書の中身は、`e585863` の時点のコードに合わせてある

## 1. 先に知らせること

**指示書の前提（「中身は、試作の `java/robustive` を、そのまま移す」）から、変わった。** ユーザーと決めて、流れと、型の名前を、Robustive-ts（1.3.0）に揃えた。**雛形の形が、試作の生成物から変わり、生成するものが増える**（`R`、コースの型、`Delegates`）。生成の道具を直すことも、あり、とユーザーは言っている。

```java
// コードから（Robustive-ts の R.domain.usecase.course.scene(値).interactedBy(actor) と同じ）
R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(accountId)
    .set(behavior).interactedBy(actor);

// HTTP の層から（Robustive-ts 1.3.0 の usecaseFrom と同じ）
R.usecaseFrom(domain, usecaseName, course, sceneName, raw, new R.Delegates(() -> new ListConversationsBehavior(…)))
    .map(usecase -> usecase.interactedBy(actor));
```

決める前に、**5 節の形で生成できるか**を、見てほしい（9 節）。こちらは、まだ公開していないので、合わせて直せる。

## 2. 状態

| もの | 状態 |
| --- | --- |
| 本体と試験 | 手元で動く（本体の試験 107 件、利用側の見本 11 件、失敗 0。人の目は、まだ通っていない） |
| 利用側の見本 | `examples/consumer/`。別の Gradle のプロジェクトから、依存として読んで、雛形の形のコード（手書き）がコンパイルでき、流れる |
| 公開（Maven Central） | **まだ**。座標と版は決まった。公開の設定は、これから |
| 公開の型のシグネチャ | 初めの公開（`0.1.0`）までは、変わることがある。変えたら、この文書を、同じ時に直す |
| 試作（robustive-java-poc）の切り替え | 頼む文書を書いた（[to-robustive-java-poc.md](./to-robustive-java-poc.md)）。まだ、渡していない |

## 3. 依存の書き方（SPEC の D-4、D-6、D-7、D-10）

```kotlin
implementation("io.github.robustive:robustive-java:0.1.0")
```

- グループ `io.github.robustive`、アーティファクト `robustive-java`。Maven Central から配る。
- 版は、セマンティック バージョニング。初めは `0.1.0`（0.x のあいだは、壊す変更で 2 桁目を上げる）。
- 対象は Java 25 以上。本体の依存は、JDK だけ。
- パッケージは **`io.github.robustive`**（試作の `robustive` から変えた）。設定の既定を、この名前にしてほしい。

**公開の前に試すとき**（今は、こちら）: このリポジトリを手元に置き、利用側の `settings.gradle.kts` に足す。依存は、`0.1.0-SNAPSHOT` で書く。

```kotlin
includeBuild("<robustive-java への道>")     // Gradle が、座標を、手元のソースのビルドに差し替える
```

手本は `examples/consumer/settings.gradle.kts`。公開したあとは、この 1 行を消すだけで、Maven Central から読む。

## 4. 公開の型

### 4.1 試作からの対応

| 試作（`robustive.*`） | ここ（`io.github.robustive.*`） |
| --- | --- |
| `Choreography<S, D>` | `ScenarioDelegate<S, D>`（メソッドの引数が変わった。4.2） |
| `Scenario`（流す芯。`run`） | 無い。`Usecase#interactedBy(actor)` |
| `Usecase`（名前の組の record） | 無い。`Usecase<S, D>` は、流せる実体 |
| `Result`（`Success`、`Failure`） | `InteractResult<S, D>`（`Success`、`Failure`） |
| `Completion` | 無い。`ScenarioDelegate#complete(result)` |
| `Start` | 無い。`R.…シーン(値)` か、`R.usecaseFrom(…)` |
| `Actor#isAuthorizedTo(Usecase)` | `Actor#isAuthorizedTo(String domain, String usecase)`（既定は `true`） |
| `NotWritten`、`FailureReason.NotWrittenYet` | `NotImplementedYet`、`FailureReason.NotImplementedYet` |
| （無い） | `Robustive`、`Robustive.UsecaseFactory<S, D>`、`Scenario<S, D>`（振る舞いを持つ側）、`ScenarioFactory<S, D>`、`DelegateProvider` |
| `Scene`、`Course`、`Context`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`@Omittable`、`@Discriminator`、`FailureReason`（ほかの顔ぶれ） | 同じ（パッケージだけ変わる） |

### 4.2 生成物が使う所のシグネチャ

```java
// R の親
public abstract class Robustive {
  protected Robustive();                                    // 上限 1,000 回と、系の時計
  protected Robustive(int stepLimit, InstantSource clock);

  // R が、コンストラクタで、ユースケースごとに呼ぶ。同じ名前を 2 回登録すると IllegalStateException
  protected final <S extends Scene, D> UsecaseFactory<S, D> register(
      String domain, String usecase, ScenarioFactory<S, D> scenarioFactory);

  // 文字の名前と、生の値から。ドメインかユースケースが登録に無ければ、空（投げない）
  public final Optional<Usecase<?, ?>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw);
  public final Optional<Usecase<?, ?>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw, DelegateProvider delegateProvider);

  public final Set<String> domains();
  public final Set<String> usecasesOf(String domain);

  // 1 つのユースケースの Usecase を作るもの。コースの型が持つ
  public static final class UsecaseFactory<S extends Scene, D> {
    public String domain();
    public String usecase();
    public Usecase<S, D> startingWith(S scene);
  }
}

@FunctionalInterface
public interface ScenarioFactory<S extends Scene, D> {       // Scenario の作り方。素のものは Scenario::new
  Scenario<S, D> create(String domain, String usecase, String id);
}

@FunctionalInterface
public interface DelegateProvider {                          // usecaseFrom に渡す。Delegates が実装する
  ScenarioDelegate<?, ?> delegateFor(String domain, String usecase);
}

// 委譲（振る舞い）。振る舞いの枠が実装する
public interface ScenarioDelegate<S extends Scene, D> {
  Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario) throws Exception;
  default Context<S, D> entry(                               // 既定は、どの名前も SceneNotFound
      String course, String sceneName, RawValues raw, Actor actor, Scenario<S, D> scenario) throws Exception;
  default boolean authorize(Actor actor, String domain, String usecase) { return true; }
  default void complete(InteractResult<S, D> result) {}
}

public class Scenario<S extends Scene, D> {                  // 継いで、振る舞いを持たせてもよい
  public Scenario(String domain, String usecase, String id);
  public final String domain();
  public final String usecase();
  public final String id();
  public final void setDelegate(ScenarioDelegate<S, D> delegate);
  …
}

public final class Usecase<S extends Scene, D> {
  public Usecase<S, D> set(ScenarioDelegate<S, D> delegate);        // 自分を返す
  public Usecase<S, D> withId(String id);
  public InteractResult<S, D> interactedBy(Actor actor);
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(Actor actor);
  public static String pathOf(String domain, String usecase, Scene scene);                       // ドメイン.ユースケース.コース.シーン
  public static String entryPathOf(String domain, String usecase, String course, String sceneName);   // ドメイン.ユースケース.endpoints.コース.シーン
  …
}

public record Context<S extends Scene, D>(S scene, D directive) {
  public static <S extends Scene, D> Context<S, D> just(S scene);
  public static <S extends Scene, D> Context<S, D> withDirective(S scene, D directive);
}
```

全部のシグネチャと、流す手順、失敗の表は、仕様の文書の 2 節。

## 5. 雛形（生成物）の形

手本は `examples/consumer/src/main/java/example/`（手で書いた、形の案。ユースケースは `messaging.listConversations` の 1 つ）。

| 生成するもの | 手本 | 試作の生成物との違い |
| --- | --- | --- |
| シーンの型（sealed interface と record） | `messaging/ListConversations.java` | 定数 `USECASE` を、持たない。ほかは同じ |
| `R`（`Robustive` を継ぐ） | `R.java` | **新しい** |
| `R.Requirements`（record） | `R.java` | **新しい** |
| `R.Delegates`（record。`DelegateProvider` を実装する） | `R.java` | **新しい** |
| ユースケースごとのコースの型 | `messaging/ListConversationsCourses.java` | **新しい** |
| 振る舞いの枠（abstract） | `messaging/ListConversationsBehaviorBase.java` | 形が変わる（下） |
| 手で書く骨組み | `messaging/ListConversationsSkeleton.java` | 印の名前（6 節） |

### 5.1 `R`、`Requirements`、`Delegates`

```java
public final class R extends Robustive {
  public final Messaging messaging;                          // ドメインごとに、フィールド

  public R() { this(Requirements.plain()); }
  public R(Requirements requirements) {
    super();
    this.messaging = new Messaging(requirements);
  }

  // ユースケースごとの、Scenario の作り方。フィールドの名前は <ドメイン>_<ユースケース>
  public record Requirements(
      ScenarioFactory<ListConversations, ResponseDirective> messaging_listConversations) {
    public Requirements { /* どのフィールドも null を断る */ }
    public static Requirements plain() { return new Requirements(Scenario::new); }      // 全部、素の Scenario
    public Requirements withMessaging_listConversations(ScenarioFactory<ListConversations, ResponseDirective> scenarioFactory) { … }
  }

  // ユースケースごとの、委譲の作り方。usecaseFrom に渡す。フィールドの型で、取り違えを、コンパイルで止める
  public record Delegates(
      Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> messaging_listConversations)
      implements DelegateProvider {
    public Delegates { /* どのフィールドも null を断る */ }

    @Override
    public ScenarioDelegate<?, ?> delegateFor(String domain, String usecase) {
      return switch (domain + "." + usecase) {
        case "messaging.listConversations" -> messaging_listConversations.get();        // その 1 つだけを呼ぶ
        default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
      };
    }
  }

  public final class Messaging {
    public final ListConversationsCourses listConversations;  // ユースケースごとに、フィールド

    private Messaging(Requirements requirements) {
      this.listConversations = new ListConversationsCourses(
          register("messaging", "listConversations", requirements.messaging_listConversations()));
    }
  }
}
```

振る舞いの持たせ方は、3 通り（手本の `Main.java` に、全部の流し方がある）。

1. `usecase.set(delegate)`（コードから流すとき）
2. `R.usecaseFrom(…, new R.Delegates(…))`（HTTP の層。要求のたびに、委譲を作る）
3. `new R(requirements)` で、振る舞いを持つ `Scenario` の作り方を、配線のときに登録する

### 5.2 コースの型

```java
public final class ListConversationsCourses {
  private final Robustive.UsecaseFactory<ListConversations, ResponseDirective> usecaseFactory;

  public final Basics basics = new Basics();                 // シーンのあるコースだけを置く
  public final Goals goals = new Goals();

  public ListConversationsCourses(Robustive.UsecaseFactory<ListConversations, ResponseDirective> usecaseFactory) { … }

  public final class Basics {
    // シーンごとに、メソッド。引数は、record の部品。返り値は Usecase
    public Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(AccountId accountId) {
      return usecaseFactory.startingWith(new ListConversations.システムは参加している会話の一覧を取得する(accountId));
    }
  }
}
```

### 5.3 振る舞いの枠

```java
public abstract class ListConversationsBehaviorBase
    implements ScenarioDelegate<ListConversations, ResponseDirective> {

  // 入口になれるシーンごとに、1 つ。生の値を受けて、最初のコンテキストを作る
  protected abstract Context<ListConversations, ResponseDirective> 入口_システムは参加している会話の一覧を取得する(
      RawValues raw, Actor actor) throws Exception;

  // バックエンドで動くシーンごとに、1 つ
  protected abstract Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(
      ListConversations.システムは参加している会話の一覧を取得する scene, Actor actor) throws Exception;

  @Override
  public boolean authorize(Actor actor, String domain, String usecase) {
    return actor.isAuthorizedTo(domain, usecase);
  }

  @Override
  public final Context<ListConversations, ResponseDirective> next(
      Context<ListConversations, ResponseDirective> to, Actor actor, Scenario<ListConversations, ResponseDirective> scenario)
      throws Exception {
    return switch (to.scene()) {
      case ListConversations.ユーザは会話の一覧を開く s ->
          throw new ShouldNotRunHere(Usecase.pathOf(scenario.domain(), scenario.usecase(), s));
      case ListConversations.システムは参加している会話の一覧を取得する s -> システムは参加している会話の一覧を取得する(s, actor);
      case ListConversations.Goals g -> throw new IllegalStateException("goals は流さない: " + …);
    };
  }

  @Override
  public final Context<ListConversations, ResponseDirective> entry(
      String course, String sceneName, RawValues raw, Actor actor, Scenario<ListConversations, ResponseDirective> scenario)
      throws Exception {
    return switch (course + "/" + sceneName) {
      case "basics/システムは参加している会話の一覧を取得する" -> 入口_システムは参加している会話の一覧を取得する(raw, actor);
      default -> throw new SceneNotFound(Usecase.entryPathOf(scenario.domain(), scenario.usecase(), course, sceneName));
    };
  }
}
```

試作の枠との違い:

- `Choreography` ではなく `ScenarioDelegate` を実装する。`usecase()` は、無い。ドメインとユースケースの名前は、`scenario.domain()`、`scenario.usecase()` から取る。
- **アクターを、コンストラクタで持たない。** `next` と `entry` の引数で受けて、シーンごとのメソッドに渡す（型は、ライブラリの `Actor`。手書きの側が、プロダクトのアクターの型に見分ける）。
- `authorize` を持つ（`actor.isAuthorizedTo(domain, usecase)`）。ライブラリは、流す前に、これを呼ぶ。

### 5.4 生の値と、入口（Robustive-ts との違い）

Robustive-ts の `usecaseFrom` は、本文を、そのまま最初のコンテキストに写し、`delegate.next` の最初の 1 歩で確かめる。Java のシーンは、型の付いた record なので、確かめていない値を入れられない。そのため、Java では:

- `usecaseFrom` が作る `Usecase` は、シーンを持たず、名前と `RawValues` を持つ。
- 流すと、最初の 1 歩だけ、`next` ではなく、委譲の `entry(course, sceneName, raw, actor, scenario)` を呼ぶ。2 歩目からは、`next`。
- 「外から始めてよいシーンか」は、枠の `entry` の `switch` に、その名前があるか、で決まる（無ければ `SceneNotFound` → 失敗の結果 `NoSuchScene`）。`goals` を入口に載せないのは、生成物の役目。
- コースとシーンの名前は、`usecaseFrom` では確かめない（ライブラリは、シーンの名前を知らない）。

## 6. `NotImplementedYet`（SPEC の D-2、D-8）

```java
public final class NotImplementedYet extends RuntimeException {
  public NotImplementedYet(String where);   // null は断る（NullPointerException）
  public String where();                     // 渡した文字のまま
}
// getMessage() は "NotImplementedYet: " + where
```

- 骨組みの中身は `throw new NotImplementedYet("<場所>");`。`check` は、この構文を数えればよい。
- ライブラリは、場所の文字の形を確かめない。
- 流すと、投げずに、`InteractResult.Failure`（`FailureReason.NotImplementedYet`）で返る。

## 7. 版が合わないとき

雛形の形と、ライブラリの版が合わないと、**利用側のコンパイルの誤り**になる（無い型、無いメソッド、sealed の `switch` の漏れ）。実行時に分かる仕組みは、置いていない。

## 8. ライブラリが持たないもの（プロダクトか、雛形の役目）

ライブラリは、ユースケースを流す仕組みだけを持つ。次は、持たない（ユーザーの方針。プロダクトの役目を、背負い込まない）。

- HTTP の道の読み方、404 や 401 への写し、本文の形の検査
- 入口の取り決めの型（画面が送る値の形。prototype-boilerplate の `Endpoints`）
- 完了のログの形（委譲の `complete(result)` で受けて、プロダクトが書く）
- 外へ出す JSON の形（`@Omittable`、`@Discriminator` は、印を配るだけ。読むのは、プロダクト）

## 9. そちらで決めてほしいこと、知らせてほしいこと

1. **5 節の形で、生成できるか。** 作りにくい所があれば、知らせてほしい。特に:
   - `Requirements` と `Delegates` は、全部のユースケースを、1 つの record に、平らに並べる（フィールドの名前は `<ドメイン>_<ユースケース>`）。ユースケースが多いと、引数が長く並ぶ。ドメインごとに入れ子にする形（`.messaging(m -> m.listConversations(…))`）のほうが作りやすい、書きやすい、なら、そちらに合わせる。これは生成物だけの話で、ライブラリは変わらない。
   - 枠が、アクターを、ライブラリの `Actor` の型で受ける（プロダクトのアクターの型を、型の引数にしていない）。
   - Java のフィールドとメソッドの名前に、ドメイン、ユースケース、シーンの名前を、そのまま使う（日本語の名前、`_` でのつなぎ）。使えない字が出るときの決まり。
2. **場所の文字の形が、指示書と、ライブラリで違う。**
   - 指示書の案: `<ドメイン>.<ユースケース>/<シーン>`
   - ライブラリの `Usecase.pathOf` ／ `entryPathOf` が作る形: `<ドメイン>.<ユースケース>.<コース>.<シーン>`、入口は `<ドメイン>.<ユースケース>.endpoints.<コース>.<シーン>`
   - 骨組みは、シーン 1 つにつき、振る舞いと入口の 2 か所で投げる。指示書の形だと、その 2 つが、同じ文字になる。
   - ライブラリは、どちらでも受ける（確かめない）。雛形で、どちらにするかを、決めて、知らせてほしい。
3. **本物の雛形ができたら、知らせてほしい。** このリポジトリの見本（`examples/consumer/` と、`src/test/java/io/github/robustive/sample/`）を、それに差し替える。
4. **試作（robustive-java-poc）の生成の道具との関係。** 試作は、自分の道具（`tools/scene-contract`）で、Java の生成物を作っている。試作の切り替え（[to-robustive-java-poc.md](./to-robustive-java-poc.md)）で、`R`、コースの型、`Delegates` を、試作の道具で作るか、`scaffold` を待つかは、まだ決まっていない。`scaffold` の Java の雛形が、いつごろ使えるかが分かると、決めやすい。
5. **Robustive-ts の側**: `usecaseFrom` と `delegateProvider` は、1.3.0 に入っている（Robustive-ts の `docs/SPEC.md` の D-18 と、`src/usecase.ts`。同じリポジトリの `docs/handoff/usecase-from.md` は、`delegateProvider` が入る前の版の説明）。TypeScript の雛形で、HTTP の層の書き方が変わるなら、そちらも見てほしい。
