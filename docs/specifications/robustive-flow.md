# Robustive-ts と同じ流れ（`R.…シーン().interactedBy(actor)`）

最終更新: 2026-12-16（2.9 節、3 節、5 節: 雛形の `R` が型の付いた `usecaseFrom` を持ち、`R.Delegates` が `DelegateProvider` でなくなった。D-19）

- 対象: ライブラリの公開の型（`io.github.robustive`）と、生成物（雛形）の形
- もとの決定: [SPEC.md](../SPEC.md) の D-12
- 根拠: [decisions/D-12-align-with-robustive-ts.md](../decisions/D-12-align-with-robustive-ts.md)
- 手本: Robustive-ts 1.2.0 の `src/usecase.ts`、`src/actor.ts`、`README.md`
- 正は SPEC。食い違ったら、SPEC を正として、ここを直す

## 1. 流れ

```java
// 1. 配線のときに、R を作る（生成物。Robustive を継ぐ）
var R = new R();                                   // 振る舞いは、あとで set で渡す形
var R = new R(requirements);                       // ユースケースごとに、Scenario の作り方を渡す形

// 2. シーンを選ぶと、ユースケース（Usecase）が返る。点ごとに、補完が効く
Usecase<ListConversations, ResponseDirective> usecase =
    R.messaging.listConversations.basics.ユーザは会話の一覧を開く();

// 3. 流す
InteractResult<ListConversations, ResponseDirective> result = usecase.interactedBy(actor);

// つなげて書ける
R.messaging.listConversations.basics.ユーザは会話の一覧を開く().interactedBy(actor);
R.messaging.listConversations.basics.ユーザは会話の一覧を開く().set(delegate).interactedBy(actor);
```

`R.…シーン(値)` を呼ぶたびに、`Scenario` を新しく 1 つ作る（Robustive-ts の `new scenario(domain, usecase, id)` と同じ）。

外から来た名前と、生の値から始めるとき（HTTP の層）は、`usecaseFrom`（D-13）。

```java
Optional<Usecase<?, ?>> usecase = R.usecaseFrom(domain, usecaseName, course, sceneName, raw);
if (usecase.isEmpty()) return notFound();          // ドメインかユースケースの名前が無い
InteractResult<?, ?> result = usecase.get().interactedBy(actor);
// コースかシーンの名前が無いときは、流した結果が、失敗（FailureReason.NoSuchScene）
```

## 2. 型（Robustive-ts との対応）

| Robustive-ts | Java | 役 |
| --- | --- | --- |
| `Robustive` | `Robustive`（抽象クラス） | 生成物の `R` の土台。ユースケースの登録、名前からの引き、流す設定 |
| `Usecase`（`UsecaseImple`） | `Usecase<S, D>` | `R.…シーン()` が返す実体。`set`、`interactedBy`、`interactedByAsync` |
| `Scenario` | `Scenario<S, D>` | 振る舞いを持つ側。`next`、`entry`、`authorize`、`complete`、`just`、`withDirective` |
| `IScenarioDelegate` | `ScenarioDelegate<S, D>` | 委譲。`next`（要る）、`entry`、`authorize`、`complete`（任意） |
| `InteractResult` | `InteractResult<S, D>`（`Success`、`Failure`） | 結果 |
| `Context` | `Context<S, D>` | シーンと指示（今のまま） |
| `Courses` | `Course` | 今のまま |
| `IActor` | `Actor` | アクター |
| （無い） | `ScenarioFactory<S, D>` | `Scenario` の作り方（`(domain, usecase, id) -> Scenario`） |
| `CourseSelector`、中の `ScenarioFactory` | `Robustive.UsecaseFactory<S, D>` | 1 つのユースケースの `Usecase` を作るもの（`register` の返り値。生成物が使う） |
| `DelegateProvider`（1.3.0） | `DelegateProvider` | 名前から作った `Usecase` の、委譲を作るもの（2.9 節） |
| `ScenarioDelegateWrapper`（1.4.0 の予定。未公開） | `ScenarioDelegateWrapper<S, D>` | 委譲を包む土台。`next`、`entry`、`authorize`、`complete` を、そのまま中へ回す。継いで、足したい所だけ上書きする（D-18）。Robustive-ts は、`entry` が無いので 3 つ。権限が無いとき、Robustive-ts は `complete` を呼ばない（5 節の「権限が無い」の行と同じ違い） |
| （無い） | `FailureReason`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`、`@Omittable`、`@Discriminator` | Java に固有（今のまま） |

無くなる名前: `Choreography`（→ `ScenarioDelegate`）、`Result`（→ `InteractResult`）、`Completion`（→ `ScenarioDelegate#complete`）、`Start`（→ `Usecase` の中に畳む。公開しない）、今の `Usecase`（名前の組の record。→ 新しい `Usecase` の `domain()` と `name()`）、今の `Scenario`（流す芯。→ `Usecase#interactedBy` の中に畳む）。

### 2.1 `Scenario<S extends Scene, D>`

```java
public class Scenario<S extends Scene, D> {
  public Scenario(String domain, String usecase, String id);
  public final String domain();
  public final String usecase();
  public final String id();

  public final ScenarioDelegate<S, D> delegate();          // 無ければ null
  public final void setDelegate(ScenarioDelegate<S, D> delegate);

  // 委譲があれば委譲へ。無ければ、下の「委譲が無いとき」
  public Context<S, D> next(Context<S, D> to, Actor actor) throws Exception;
  public Context<S, D> entry(String course, String sceneName, RawValues raw, Actor actor) throws Exception;
  public boolean authorize(Actor actor);
  public void complete(InteractResult<S, D> result);

  public final Context<S, D> just(S next);
  public final Context<S, D> withDirective(S next, D directive);
}
```

- 継いで使える（README の形）。継いだクラスは、コンストラクタで `setDelegate(...)` するか、`next` などを上書きする。
- `usecase.set(delegate)` は、`scenario.setDelegate(delegate)` と同じ（あとから渡したものが勝つ。Robustive-ts と同じ）。
- 委譲が無いとき: `next` と `entry` は `IllegalStateException`（文に、ドメインとユースケースを入れる）。`authorize` は `true`（だれでも可。Robustive-ts と同じ）。`complete` は何もしない。

### 2.2 `ScenarioDelegate<S extends Scene, D>`

```java
public interface ScenarioDelegate<S extends Scene, D> {
  Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario) throws Exception;

  // 入口の無い名前は SceneNotFound。既定は、どの名前も SceneNotFound
  default Context<S, D> entry(String course, String sceneName, RawValues raw, Actor actor, Scenario<S, D> scenario) throws Exception;

  default boolean authorize(Actor actor, String domain, String usecase) { return true; }
  default void complete(InteractResult<S, D> result) {}
}
```

- 振る舞いは、止めて待つ形（同期）で書く。非同期の型を返さない。
- 決まった失敗は、例外で表す（今のまま）: `SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`。

### 2.3 `Usecase<S extends Scene, D>`

```java
public final class Usecase<S extends Scene, D> {
  public String id();
  public String domain();
  public String name();                    // ユースケースの名前（Robustive-ts の usecase.name）
  public String course();                  // 始めのコースの名前（入口からなら、外から来たまま）
  public String scene();                   // 始めのシーンの名前（同上）
  public boolean startsFromEntry();

  public Usecase<S, D> withId(String id);                 // id を変えた写し（Scenario も作り直す）
  public Usecase<S, D> set(ScenarioDelegate<S, D> delegate);   // 自分を返す

  public InteractResult<S, D> interactedBy(Actor actor);
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(Actor actor);

  public String pathOf(Scene scene);                       // ドメイン.ユースケース.コース.シーン
  public String entryPathOf(String course, String sceneName);   // ドメイン.ユースケース.endpoints.コース.シーン
  public String toString();                                // ドメイン.ユースケース
}
```

- 作るのは、`Robustive` の口だけ（コンストラクタは、公開しない）。
- id は、作るときに新しく作る（`UUID`）。決まった id で流すときは `withId`。写しは、`Scenario` を作り直し、もとに `set` で渡してあった委譲を、引き継ぐ。もとの `Usecase` は、変わらない。
- `interactedBy` は、いつも、始めのコンテキスト（か入口）から流す。1 つの `Usecase` を 2 回流してもよい（状態を持ち越さない）。Robustive-ts の `progress` と `currentContext` は、置かない（7 節）。
- `pathOf` と `entryPathOf` は、`static` の形（`Usecase.pathOf(domain, usecase, scene)`）も置く（生成物が、`Usecase` を持たない所から使う）。

### 2.4 `interactedBy` の手順

1. `scenario.authorize(actor)` が `false` なら、振る舞いを 1 つも呼ばずに、失敗（`FailureReason.NotAuthorized`）。
2. シーンから始めるときは、そのシーンが最初のコンテキスト。入口から始めるときは、最初の 1 歩で `scenario.entry(course, sceneName, raw, actor)` を呼ぶ。
3. コンテキストが止まる（goals のシーンか、指示がある）まで、`scenario.next(current, actor)` を呼ぶ。
4. 振る舞いを呼んだ回数（入口を含む）が、上限に着いても止まらなければ、失敗（`StepLimitExceeded`）。
5. 結果を作り、`scenario.complete(result)` を、ちょうど 1 回呼んでから、返す。

| 起きたこと | 結果 |
| --- | --- |
| goals か、指示のあるコンテキストに着いた | `Success` |
| 権限が無い | `Failure`（`NotAuthorized`）。`complete` を呼ぶ（**Robustive-ts は、投げて、呼ばない。ここは変えている**） |
| `SceneNotFound` | `Failure`（`NoSuchScene`） |
| `ShouldNotRunHere` | `Failure`（`NotRunHere`） |
| `NotImplementedYet` | `Failure`（`NotImplementedYet`） |
| ほかの `Exception`（委譲が無い、を含む） | `Failure`（`BehaviorThrew`）。`InterruptedException` は、割り込みの印を立て直す |
| 上限に着いた | `Failure`（`StepLimitExceeded`） |
| `Error`（メモリが尽きた、など） | 捕まえない。`complete` は呼ばない |
| `complete` が投げた | そのまま出る。結果は返らない |

### 2.5 `interactedByAsync`

新しい仮想スレッド（名前は `robustive-<ドメイン>.<ユースケース>-<id>`）を 1 つ作り、その中で `interactedBy(actor)` を呼び、結果で `CompletableFuture` を完了する。すぐに戻る。`interactedBy` から例外か `Error` が出たときは、`CompletableFuture` を、その例外で完了する。

- **本体で、非同期の型を使ってよいのは、ここだけ。** 振る舞い（`ScenarioDelegate`、`Scenario`）の側には、入れない（層の守りの試験で確かめる）。
- 呼んだスレッドに結び付いたもの（開いているトランザクション、ログの文脈）は、引き継がない。トランザクションは、振る舞いの中で開く。

### 2.6 `InteractResult<S extends Scene, D>`

```java
public sealed interface InteractResult<S extends Scene, D> {
  String id();
  String domain();
  String usecase();
  Actor actor();
  List<Context<S, D>> performedScenario();   // 変えられない並び
  Instant startAt();
  Instant endAt();
  Duration elapsed();                        // 単調な時計で測る

  record Success<S, D>(...) implements InteractResult<S, D> { Context<S, D> lastSceneContext(); }
  record Failure<S, D>(..., FailureReason reason) implements InteractResult<S, D> { Optional<Context<S, D>> failedSceneContext(); }
}
```

`failedSceneContext` は、最後に通ったコンテキスト（1 つも通っていなければ、空）。`FailureReason` の顔ぶれは、今のまま。

- 結果は、始め方（入口からか、シーンからか）を持たない。要るときは、`Usecase` の `startsFromEntry()`、`course()`、`scene()` を見る。
- `endAt` は、終わりに、時計を読み直した値。`elapsed` は、単調な時計で測るので、`endAt - startAt` と、少し食い違うことがある。

### 2.7 `Actor`

```java
public interface Actor {
  default boolean isAuthorizedTo(String domain, String usecase) { return true; }
}
```

`interactedBy` は、これを直には呼ばない（Robustive-ts と同じ）。委譲の `authorize` から呼ぶ（雛形の枠が、そう書く）。

### 2.8 `Robustive` と `ScenarioFactory`

```java
@FunctionalInterface
public interface ScenarioFactory<S extends Scene, D> {
  Scenario<S, D> create(String domain, String usecase, String id);
}

public abstract class Robustive {
  public static final int DEFAULT_STEP_LIMIT = 1_000;
  protected Robustive();                                  // 既定の上限と、系の時計
  protected Robustive(int stepLimit, InstantSource clock);

  // 生成物（R）が、コンストラクタで呼ぶ。同じ名前を 2 回登録したら IllegalStateException。空の名前は IllegalArgumentException
  protected final <S extends Scene, D> UsecaseFactory<S, D> register(String domain, String usecase, ScenarioFactory<S, D> scenarioFactory);

  // 名前と、生の値から、ユースケースを作る（HTTP の層が使う。Robustive-ts 2.0.0 の usecaseFrom に当たる）。
  // ドメインかユースケースの名前が登録に無ければ、空（投げない）。コースとシーンの名前は、ここでは確かめない
  // 名前が登録にあるときだけ、course、sceneName、raw の null を断る（NullPointerException）。null の名前は、空
  public final Optional<Usecase<?, ?>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw);

  // 同じ。加えて、名前が登録にあるときだけ、delegateProvider.delegateFor(domain, usecase) を 1 回呼び、返った委譲を set する
  // （Robustive-ts 1.3.0 の 7 つめの引数。D-14）。delegateProvider が null、delegateFor が null を返すと NullPointerException
  public final Optional<Usecase<?, ?>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw, DelegateProvider delegateProvider);
  public final Set<String> domains();
  public final Set<String> usecasesOf(String domain);

  // 1 つのユースケースの Usecase を作るもの（生成物が使う。ScenarioFactory は Scenario を、UsecaseFactory は Usecase を作る）
  public static final class UsecaseFactory<S extends Scene, D> {
    public String domain();
    public String usecase();
    public Usecase<S, D> startingWith(S scene);                                   // シーンから
    public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);   // 生の値から（入口から）。型が残る。D-17
  }
}
```

### 2.9 `DelegateProvider`

```java
@FunctionalInterface
public interface DelegateProvider {
  ScenarioDelegate<?, ?> delegateFor(String domain, String usecase);
}
```

- 名前から作った `Usecase` の、委譲を作るもの。要求ごとの値（セッションなど）を、委譲のコンストラクタで渡したいときに使う。
- **委譲の型が、そのユースケースのものかは、ライブラリでは確かめられない**（名前が `String` のため。Robustive-ts は、名前が型なので、コンパイラが確かめる）。型を守りたいときは、この口ではなく、生成物の `R` が持つ、型の付いた `usecaseFrom(…, R.Delegates)`（3 節）を使う。
- 型の合わない委譲を返しても、作るときには投げない。流すと、その委譲の振る舞いが、そのまま呼ばれる。
  - 委譲の `entry` が、その名前を知らなければ、失敗（`NoSuchScene`）。
  - 知っていれば、その委譲のシーンで流れて、成功が返る。結果のシーンを、もとのユースケースの型として読んだ所で、`ClassCastException`。
- 呼ぶ順: `Usecase` を作る（`course`、`sceneName`、`raw` の `null` は、ここで断る）→ `delegateFor` を 1 回呼ぶ → `set`。`delegateFor` が投げた例外は、包まずに出る。

## 3. 生成物（雛形）の形

ライブラリには、Proxy に当たる仕組みが無い。補完の効く `R.ドメイン.ユースケース.コース.シーン(値)` は、生成物が、型とメソッドで持つ。生成するのは robustive-harness-ts の `scaffold`（形は、先方の返事 [from-robustive-harness-ts-scaffold-shape.md](../handoff/from-robustive-harness-ts-scaffold-shape.md) で決まった。SPEC の D-15）。利用側の見本（`examples/consumer/`）は、その形に揃えて、手で書いたもの。

```java
// R.java（生成物）
public final class R extends Robustive {
  public final Messaging messaging;

  public R() { this(Requirements.plain()); }
  public R(Requirements requirements) { ...; this.messaging = new Messaging(requirements.messaging()); }

  /** ユースケースごとの、Scenario の作り方（ドメインごとに入れ子）。書かなければ、素の Scenario（振る舞いは set で渡す） */
  public record Requirements(Messaging messaging, ...) {
    public static Requirements plain();
    public Requirements withMessaging(UnaryOperator<Messaging> change);

    public record Messaging(ScenarioFactory<ListConversations, ResponseDirective> listConversations, ...) {
      public static Messaging plain();
      public Messaging withListConversations(ScenarioFactory<ListConversations, ResponseDirective> scenarioFactory);
    }
  }

  /** ユースケースごとの、委譲の作り方（ドメインごとに入れ子） */
  public record Delegates(Messaging messaging, ...) {                          // DelegateProvider は、実装しない
    public record Messaging(Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations, ...) {}
  }

  /** 名前と生の値から。型の付いたまま、振る舞いを渡す。ドメイン → ユースケースの、入れ子の switch（D-19） */
  public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw, Delegates delegates);

  public final class Messaging {
    public final ListConversationsCourses listConversations;
  }
}

// ユースケースごと（生成物）
public final class ListConversationsCourses {
  public final Basics basics;
  public final Goals goals;

  public final class Basics {
    public Usecase<ListConversations, ResponseDirective> ユーザは会話の一覧を開く();
    public Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(AccountId accountId);
  }
  public final class Goals { ... }
}
```

- シーンの型（sealed interface と record）は、今のまま。ただし、名前の組の定数（`USECASE`）は、持たない。ドメインとユースケースの名前は、`scenario.domain()`、`scenario.usecase()` から取り、場所の文字は `Usecase.pathOf(domain, usecase, scene)` で作る。
- `Requirements` は、ドメインごとの record を並べた record。ドメインの record が、そのドメインのユースケースの `ScenarioFactory` を並べる。どちらも `plain()`（全部、素の `Scenario`）を持ち、外は `with<ドメイン>(UnaryOperator)`、中は `with<Usecase>(factory)` を持つ。どのフィールドも、null を断る。
- コースの型（`<Usecase>Courses`）は、`Robustive.UsecaseFactory` を受ける公開のコンストラクタと、シーンのあるコースごとの中の型（`Basics`、`Alternatives`、`Goals`）を持つ。シーンの無いコースは、置かない。
- 振る舞いの枠（`<Usecase>BehaviorBase`）は、`ScenarioDelegate` を実装し、`next` を、シーンの型への `switch` で振り分ける。アクターは、コンストラクタで持たず、`next` の引数で受けて、シーンごとのメソッドに渡す（型は `Actor`。型の引数にしない。プロダクトのアクターの型には、枠か、手で書く側が見分ける。D-15）。
- 枠の `authorize` は、`actor.isAuthorizedTo(domain, usecase)` を返す。
- `Delegates` は、ドメインごとの record を並べた record（`DelegateProvider` は、実装しない）。ドメインの record が、そのドメインのユースケースの、委譲の作り方（`Supplier<ScenarioDelegate<S, D>>`）を並べる。並びと名前は、`Requirements` と同じ。`plain()` や `with…` は、持たない（全部のフィールドを書かせる）。どのフィールドも、null を断る。
- `R` の `usecaseFrom(domain, usecase, course, sceneName, raw, delegates)` は、名前で振り分けて、見つかったユースケースの `UsecaseFactory#usecaseFrom(course, sceneName, raw)` を呼び、その `Supplier` だけを 1 回呼んで、`set` する。ドメインかユースケースが null か、登録に無ければ、空（`Supplier` は呼ばない）。`delegates` が null なら、名前に関わらず `NullPointerException`。ドメインのクラスが、`register` の結果を、`private` のフィールド（`<ユースケース>Factory`）でも持つ。
- **名前から作った `Usecase<?, ?>`（`R.usecaseFrom(…)`）には、型の付いた委譲を、あとから `set` できない**（未検査のキャストが要る）。HTTP の層から流すユースケースの振る舞いは、次のどちらかで持たせる。
  - `Requirements` で、振る舞いを持つ `Scenario` の作り方を、配線のときに登録する（README の形）。
  - 生成物の `R` の `usecaseFrom` に、`Delegates` を渡す（要求のたびに、委譲を作る形。返る `Usecase` に、指示の型が残る）。

```java
R.usecaseFrom(domain, usecaseName, course, sceneName, raw,
    new R.Delegates(new R.Delegates.Messaging(() -> new ListConversationsBehavior(db, session))));
```
- 手本: `examples/consumer/src/main/java/example/`（`R.java`、`messaging/ListConversationsCourses.java`、`ListConversationsBehaviorBase.java`、`ListConversationsScenario.java`、`Main.java`）。

## 4. 守ること

- 本体は、JDK だけを読む。
- 振る舞いの側（`Scenario`、`ScenarioDelegate`）に、非同期の型を入れない。入れてよいのは `Usecase#interactedByAsync` の返り値だけ。
- `complete` は、成功でも失敗でも、ちょうど 1 回（`Error` のときを除く）。
- 失敗は、投げずに、結果で返す（`Error` と、`complete` が投げたときを除く）。
- 振る舞いを呼ぶ回数は、上限を超えない。
- `ScenarioDelegate` にメソッドを足すときは、同じコミットで、`ScenarioDelegateWrapper` にも、中へ回す実装を足す（試験が、漏れを落とす）。
- `R.…シーン(値)` を呼ぶたびに、新しい `Scenario`。1 回の実行の状態を、ほかの実行に持ち越さない。

## 5. Robustive-ts と変えている所

| 所 | Robustive-ts | Java | 理由 |
| --- | --- | --- | --- |
| 同期 | `Promise` | 同期。加えて `interactedByAsync`（仮想スレッド） | 振る舞いを、非同期の型に染めない |
| 権限が無い | 投げる。`complete` を呼ばない | 失敗の結果。`complete` を呼ぶ | 失敗の扱いを 1 か所に。断ったことを、ログに残す |
| 名前から作る口 | `usecaseFrom(domain, usecase, course, scene, values?, id?, delegateProvider?)`（1.3.0） | `usecaseFrom(domain, usecase, course, sceneName, raw)`。id は `withId` | 呼ぶ側の形を揃えた（D-13） |
| 委譲を作るものの型の検査 | 名前が型なので、コンパイラが確かめる | ライブラリの口（`DelegateProvider`）は確かめない。生成物の `R` の `usecaseFrom` が、`Delegates` のフィールドの型と、枝ごとの `UsecaseFactory` の型で守る | 名前が `String`（D-14、D-19） |
| 生の値の扱い | 最初のコンテキストに、そのまま写す。`delegate.next` の最初の 1 歩で確かめる | 委譲の `entry` が、`RawValues` から最初のコンテキストを作る | 型の付いていない値を、シーンの record に入れられない |
| コースとシーンの名前が無い | 作る時点で `undefined` | 流したときの失敗（`NoSuchScene`） | ライブラリは、シーンの名前を知らない（振る舞いの `entry` が知っている） |
| 上限 | 無い | 1,000 回（変えられる） | 回り続けないための止め |
| `R` の作り | `Proxy`（実行時） | 生成物（型とメソッド） | Java に、同じ仕組みが無い |
| `Scenario` の作り | コンストラクタを登録 | 作り方（`ScenarioFactory`）を登録 | 振る舞いが、DB などの口を持つ |
| `set` の返り値 | 無い | 自分を返す | つなげて書くため |
| 失敗の中身 | `error: Error` | `FailureReason`（sealed） | `switch` で、漏れなく扱う |

## 6. 決まっていないこと

なし。

## 7. 確かめていないこと、置いていないもの

1. 本物の雛形（robustive-harness-ts の `examples/app-java/java/`）を、Gradle で、このライブラリへの依存（座標、`includeBuild`）として組み立てること（先方は、`javac` を直に流して確かめた）。雛形の印の文字と、`Usecase.pathOf` の出力を、1 つずつ照らすこと。
2. Robustive-ts の `progress`（1 歩ずつ進める）、`currentContext`、`keys`（名前を文字で引く口）、`typeGuards` は、置いていない。求めが出たら足す。
3. 仮想スレッドで流したとき、振る舞いの中の JDBC などが、スレッドを止めて困らないか（Java 24 から、`synchronized` で仮想スレッドが留まる問題は直っているはず。確かめていない）。
