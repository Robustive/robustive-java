# 返事: Robustive の Java の実行の仕組み（robustive-harness-ts 向け）

最終更新: 2026-12-16（4.2 節と 10 節: `UsecaseFactory#usecaseFrom` を足した知らせと、`R` に型の付いた振り分けを作る案の申し送り。D-17）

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

**5 節の形で生成できる、と先方から返事が来た**（9 節）。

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
    // 足した（D-17）。生の値から、入口から始める。Robustive#usecaseFrom と違い、型が残る。今の雛形は、使っていない（10 節）
    public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);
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

`Requirements` と `Delegates` は、ドメインごとに入れ子（先方の返事で決まった形。正は、そちらの `docs/specifications/scaffold-java.md` と、雛形の実物 `examples/app-java/java/`）。

```java
public final class R extends Robustive {
  public final Messaging messaging;                          // ドメインごとに、フィールド

  public R() { this(Requirements.plain()); }
  public R(Requirements requirements) {
    super();
    this.messaging = new Messaging(requirements.messaging());
  }

  // ユースケースごとの、Scenario の作り方（ドメインごとに入れ子）
  public record Requirements(Messaging messaging) {
    public static Requirements plain() { return new Requirements(Messaging.plain()); }  // 全部、素の Scenario
    public Requirements withMessaging(UnaryOperator<Messaging> change) { … }

    public record Messaging(ScenarioFactory<ListConversations, ResponseDirective> listConversations) {
      public static Messaging plain() { return new Messaging(Scenario::new); }
      public Messaging withListConversations(ScenarioFactory<ListConversations, ResponseDirective> scenarioFactory) { … }
    }
  }

  // ユースケースごとの、委譲の作り方（ドメインごとに入れ子）。usecaseFrom に渡す。フィールドの型で、取り違えを、コンパイルで止める
  public record Delegates(Messaging messaging) implements DelegateProvider {
    public record Messaging(Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations) {}

    @Override
    public ScenarioDelegate<?, ?> delegateFor(String domain, String usecase) {
      return switch (domain) {
        case "messaging" ->
            switch (usecase) {
              case "listConversations" -> this.messaging.listConversations().get();     // その 1 つだけを呼ぶ
              default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
            };
        default -> throw new IllegalStateException("登録に無い: " + domain + "." + usecase);
      };
    }
  }

  public final class Messaging {
    public final ListConversationsCourses listConversations;  // ユースケースごとに、フィールド

    private Messaging(Requirements.Messaging requirements) {
      this.listConversations = new ListConversationsCourses(
          register("messaging", "listConversations", requirements.listConversations()));
    }
  }
}
```

どの record も、フィールドの null を断る。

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

## 9. 決まったこと（先方の返事）

前の版の、この節の問いには、先方の返事（写しは [from-robustive-harness-ts-scaffold-shape.md](./from-robustive-harness-ts-scaffold-shape.md)）で、答えが出た。こちらの決定は、SPEC の D-15。

| 問い | 決まったこと |
| --- | --- |
| `Requirements` と `Delegates` の並べ方 | ドメインごとに入れ子（5.1 節） |
| 枠が受けるアクターの型 | ライブラリの `Actor` のまま（型の引数にしない） |
| 場所の文字の形 | ライブラリの形（`Usecase.pathOf`／`entryPathOf` の出力） |
| 本物の雛形 | できた（先方の `examples/app-java/java/`）。こちらの見本は、その形に揃えて、手で書いたもの |
| 試作の生成の道具との関係 | 試作の切り替えは、`scaffold` を使える |

残っていること:

1. 公開の型のシグネチャ（4.2 節）を変えるときは、この文書を直して、知らせる。
2. Maven Central に出たら、知らせる。
3. 先方が確かめていないこと（Gradle でのビルド、座標での依存、`includeBuild`。雛形の印の文字と `Usecase.pathOf` の出力を、1 つずつ照らすこと）は、こちらでも、まだ確かめていない。

## 10. 返事のあとで、足したもの（知らせと、申し送り）

### 10.1 `UsecaseFactory#usecaseFrom(course, sceneName, raw)` を公開にした（SPEC の D-17）

**足しただけ。今の雛形は、そのままコンパイルできる。** 試作（robustive-java-poc）からの提案を受けて、ユーザーが決めた。

```java
// Robustive.UsecaseFactory<S, D>
public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);
```

- 動きは、`Robustive#usecaseFrom(domain, usecase, course, sceneName, raw)` で作った `Usecase` と同じ（最初の 1 歩で、委譲の `entry` が呼ばれる。コースとシーンの名前は、流したときに確かめる）。
- 違いは、ユースケースが型で決まっているので、`Usecase<S, D>` が返り、型の付いた委譲を `set` できること。

### 10.2 申し送り: `R` に、型の付いた振り分けを作る案（決めるのは、そちらとユーザー）

今の `R.usecaseFrom(…, delegates)`（ライブラリの口）は、`Usecase<?, ?>` を返す。HTTP の層は、指示を `instanceof` で確かめることになる（試作が、そうしている）。ライブラリの中にも、未検査のキャストが 1 つある（名前から引いた委譲を `set` する所）。

`R`（生成物）は、`register` の結果を、型の付いたまま持っている。`R` の中で、名前で振り分ければ、どちらも無くせる。

```java
// R に足す案。Delegates.delegateFor と、同じ形の switch
public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
    String domain, String usecase, String course, String sceneName, RawValues raw, Delegates delegates) {
  return switch (domain) {
    case "lending" ->
        switch (usecase) {
          case "borrowBook" ->
              Optional.of(borrowBookFactory.usecaseFrom(course, sceneName, raw).set(delegates.lending().borrowBook().get()));
          case "returnBook" ->
              Optional.of(returnBookFactory.usecaseFrom(course, sceneName, raw).set(delegates.lending().returnBook().get()));
          default -> Optional.empty();
        };
    default -> Optional.empty();
  };
}
```

- 指示の型が、全部のユースケースで同じなら、返り値に残る（`InteractResult<?, ResponseDirective>`）。
- 確かめたこと: この形が、未検査のキャストも `@SuppressWarnings` も無しで、コンパイルでき、流れる（こちらの試験 `UsecaseFactoryUsecaseFromTest`。`Robustive` を継いだ試験用のクラスに、手で書いた。`-Xlint:unchecked` の警告は 0、とサブエージェントが見た）。
- 確かめていないこと: 道具で作りやすいか。`Robustive#usecaseFrom`（6 引数）と、引数の型（`Delegates` と `DelegateProvider`）で重ね定義になるので、名前を変える要があるか。`R` が、`register` の結果を、コースの型に渡すだけでなく、自分でも持つ形にする要がある。
- 急がない。今の形（`Robustive#usecaseFrom` に `Delegates` を渡す）でも、振る舞いの取り違えは、`Delegates` のフィールドの型で止まる。
