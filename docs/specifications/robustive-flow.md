# Robustive-ts と同じ流れ（`R.…シーン().interactedBy(actor)`）

最終更新: 2026-12-20（シーンの印の名前を `Scene` から `Scenes` に変えた（型の表、コードの抜粋、5 節）。仕組みは変えていない。D-29）

- 対象: ライブラリの公開の型（`io.github.robustive`）と、生成物（雛形）の形
- もとの決定: [SPEC.md](../SPEC.md) の D-12。権限まわりは D-21〜D-28。シーンの印の名前は D-29
- 根拠: [decisions/D-12-align-with-robustive-ts.md](../decisions/D-12-align-with-robustive-ts.md)
- 手本: Robustive-ts 1.2.0 の `src/usecase.ts`、`src/actor.ts`、`README.md`。権限まわりは Robustive-ts 1.5.0（未公開。先方のブランチ `feature/authorizations`。こちらでは、コードを当てて流していない。7 節）
- 正は SPEC。食い違ったら、SPEC を正として、ここを直す

## 1. 流れ

```java
// 1. 配線のときに、R を作る（生成物。Robustive を継ぐ。ユースケースごとに、Scenario の作り方と、始めてよいかを確かめる関数を register する）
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

外から来た名前と、生の値から始めるとき（HTTP の層）は、生成物の `R` が持つ `usecaseFrom`（D-19。ライブラリには、名前から引く口は無い。D-20）。

```java
Optional<Usecase<?, ResponseDirective>> usecase =
    R.usecaseFrom(domain, usecaseName, course, sceneName, raw, delegates);   // delegates は R.Delegates
if (usecase.isEmpty()) return notFound();          // ドメインかユースケースの名前が無い
InteractResult<?, ResponseDirective> result = usecase.get().interactedBy(actor);
// コースかシーンの名前が無いときは、流した結果が、失敗（FailureReason.NoSuchScene）
```

入口から流すと、最初に委譲の `validateEntry` が、アクターと生の値を確かめて、始めのシーンを作る（たとえば、アクターから名義を足す）。作れないとき（サインインしていない、値が正しくない）は、入口が、そのことを表すゴールを返し、権限を確かめずに終える。作れたら、権限（`register` に渡した `Authorizer` と、委譲の `authorize` の AND）を確かめる。権限が無ければ、委譲の `unauthorized` が返すゴールで終えるか、断る（2.4 節）。

```java
// サインインしていない人が、入口から流す。名義が無いので、入口が、サインインを求めるゴールを返す（表を通らない）
R.usecaseFrom("messaging", "listConversations", "basics", "システムは参加している会話の一覧を取得する",
    RawValues.empty(), delegates).orElseThrow().interactedBy(nobody);
// Success。unauthorized() == false。performedScenario は [サインインしていない場合_システムはサインインを求める]

// 名義は持つが、表が許していない種別の人が、同じ入口から流す。入口は始めのシーンを作り、表が断り、振る舞いの unauthorized がゴールを返す
R.usecaseFrom(...).orElseThrow().interactedBy(guest);
// Success。unauthorized() == true。performedScenario は [システムは参加している会話の一覧を取得する, 権限が無い場合_システムはエラー画面を表示する（403）]
```

## 2. 型（Robustive-ts との対応）

| Robustive-ts | Java | 役 |
| --- | --- | --- |
| `Robustive` | `Robustive`（抽象クラス） | 生成物の `R` の土台。ユースケースの登録（`register` は 4 引数。`Authorizer` を受ける）、流す設定 |
| `Usecase`（`UsecaseImple`） | `Usecase<S, D>` | `R.…シーン()` が返す実体。`set`、`interactedBy`、`interactedByAsync` |
| `Scenario` | `Scenario<S, D>` | 振る舞いを持つ側。`next`、`validateEntry`、`authorize`、`unauthorized`、`complete`、`just`、`withDirective` |
| `IScenarioDelegate` | `ScenarioDelegate<S, D>` | 委譲。`next`（要る）、`validateEntry`、`authorize`、`unauthorized`、`complete`（任意）。`validateEntry` は Java だけ |
| `InteractResult` | `InteractResult<S, D>`（`Success`、`Failure`） | 結果。`Success#unauthorized()`（Robustive-ts 1.5.0 の `unauthorized: true`） |
| `Scenes`（コースごとの、シーンの定義の型。プロダクトは、`Scenes<D, U>` のような別名で引くことが多い） | `Scenes`（印。`Scenes.Basic`、`Scenes.Alternative`、`Scenes.Goal`） | シーンの印（ユースケースのシーンの、どれか）。生成したユースケースの sealed interface が継ぎ、コースの sealed interface が、コースの印を継ぐ。`Scenes.nameOf`、`Scenes.courseOf`。型引数は `S extends Scenes`（D-29。前は `Scene`） |
| `Context` | `Context<S, D>` | シーンと指示（今のまま） |
| `Courses` | `Course` | 今のまま |
| `IActor` | `Actor` | アクター。`Enum<?> kind()` だけを持つ（Robustive-ts 1.5.0 の `IActor` の `readonly kind` は文字。Java は enum。D-28） |
| シナリオの `static authorizations` と、`IActor` の `kind`（1.5.0） | `Authorizer` | 「このアクターが、このコースのこのシーンから始めてよいか」を確かめる関数。表と種別は、生成物が持ち、`register` に関数を渡す（D-22） |
| （無い） | `ScenarioFactory<S, D>` | `Scenario` の作り方（`(domain, usecase, id) -> Scenario`） |
| `CourseSelector`、中の `ScenarioFactory` | `Robustive.UsecaseFactory<S, D>` | 1 つのユースケースの `Usecase` を作るもの（`register` の返り値。生成物が使う） |
| `usecaseFrom`、`DelegateProvider`（1.3.0） | （ライブラリには無い） | 名前から引く口は、生成物の `R` の `usecaseFrom(…, R.Delegates)` が受け持つ（3 節、5 節。D-20） |
| `ScenarioDelegateWrapper`（1.4.0） | `ScenarioDelegateWrapper<S, D>` | 委譲を包む土台。`next`、`validateEntry`、`authorize`、`unauthorized`、`complete` を、そのまま中へ回す。継いで、足したい所だけ上書きする（D-18）。Robustive-ts 1.5.0 は、`validateEntry` が無いので 4 つ（`next`、`authorize`、`unauthorized`、`complete`）。権限が無く行き先も無いとき、Robustive-ts は `complete` を呼ばない（5 節の「権限が無い」の行と同じ違い） |
| （無い） | `FailureReason`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`、`@Omittable`、`@Discriminator` | Java に固有（今のまま） |

無くなる名前: `Choreography`（→ `ScenarioDelegate`）、`Result`（→ `InteractResult`）、`Completion`（→ `ScenarioDelegate#complete`）、`Start`（→ `Usecase` の中に畳む。公開しない）、今の `Usecase`（名前の組の record。→ 新しい `Usecase` の `domain()` と `name()`）、今の `Scenario`（流す芯。→ `Usecase#interactedBy` の中に畳む）。

### 2.1 `Scenario<S extends Scenes, D>`

```java
public class Scenario<S extends Scenes, D> {
  public Scenario(String domain, String usecase, String id);
  public final String domain();
  public final String usecase();
  public final String id();

  public final ScenarioDelegate<S, D> delegate();          // 無ければ null
  public final void setDelegate(ScenarioDelegate<S, D> delegate);

  // 委譲があれば委譲へ。無ければ、下の「委譲が無いとき」
  public Context<S, D> next(Context<S, D> to, Actor actor) throws Exception;
  public Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw) throws Exception;
  public boolean authorize(Actor actor, String course, String sceneName);
  public Context<S, D> unauthorized(Actor actor, String course, String sceneName) throws Exception;
  public void complete(InteractResult<S, D> result);

  public final Context<S, D> just(S next);
  public final Context<S, D> withDirective(S next, D directive);
}
```

- 継いで使える（README の形）。継いだクラスは、コンストラクタで `setDelegate(...)` するか、`next` などを上書きする。
- `usecase.set(delegate)` は、`scenario.setDelegate(delegate)` と同じ（あとから渡したものが勝つ。Robustive-ts と同じ）。
- 委譲が無いとき: `next` と `validateEntry` は `IllegalStateException`（文に、ドメインとユースケースを入れる）。`authorize` は `true`（だれでも可。Robustive-ts と同じ。`Authorizer` は、委譲が無くても呼ばれる）。`unauthorized` は `null`（行き先なし）。`complete` は何もしない。
- `authorize` は、委譲の `authorize(actor, domain(), usecase(), course, sceneName)` を呼ぶ。`unauthorized` は、委譲の `unauthorized(actor, course, sceneName, this)` を呼ぶ。

### 2.2 `ScenarioDelegate<S extends Scenes, D>`

```java
public interface ScenarioDelegate<S extends Scenes, D> {
  Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario) throws Exception;

  // 入口（Java だけ）。アクターと生の値を確かめて、始めのシーンを作る。権限の確かめより先に、だれに対しても呼ばれる。
  // 入口の無い名前は SceneNotFound。既定は、どの名前も SceneNotFound
  default Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario) throws Exception;

  // 始めのコースとシーンの名前を受ける。既定は true（だれでも可）
  default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName) { return true; }

  // 権限が無かったときの行き先。goals のシーンを返せば、成功（unauthorized() == true）で終える。既定は null（行き先なし）
  default Context<S, D> unauthorized(Actor actor, String course, String sceneName, Scenario<S, D> scenario) throws Exception { return null; }

  default void complete(InteractResult<S, D> result) {}
}
```

- 振る舞いは、止めて待つ形（同期）で書く。非同期の型を返さない。
- 決まった失敗は、例外で表す（今のまま）: `SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`。
- `validateEntry` の役目は、アクターと、外から来た生の値を確かめて、始めのシーンを作ること（D-27。たとえば、アクターから名義を足して、始めのシーンの record を作る）。権限の確かめより先に、だれに対しても呼ばれる。終わりのシーン（ゴールか、指示つき）を返したら、権限を確かめずに、そのシーンで終える。表を通らないので、ここで返すゴールは、アクターと値の理由のもの（サインインしていない、値が正しくない）だけにする。データを引いて返さない。副作用を書かない（権限の無い相手にも走る）。
- 行き先を書く所は 2 つ: 入口（始めのシーンを作れないとき）と、`unauthorized`（作れたが、表か `authorize` が許していないとき）。入口が返したゴールには、権限で断った印（`unauthorized()`）は付かない。
- `authorize` と `unauthorized` に渡るコースとシーンの名前は、始めのシーンのもの。入口から始めたときは、外から来た名前のまま（`validateEntry` が返したシーンの名前ではない）。シーンから始めたときは、そのシーンのコースと名前。
- `unauthorized` が返したもののコースが goals（`Scenes.courseOf` で見る。指示が付いているだけでは、goal としない）なら、行き先として使う。`null` か、goals でないシーンなら、`FailureReason.NotAuthorized`。投げたときは、`next` が投げたときと同じ扱い（`NotImplementedYet` なら `NotImplementedYet`、ほかは種類ごと）。

### 2.3 `Usecase<S extends Scenes, D>`

```java
public final class Usecase<S extends Scenes, D> {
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

  public String pathOf(Scenes scene);                       // ドメイン.ユースケース.コース.シーン
  public String entryPathOf(String course, String sceneName);   // ドメイン.ユースケース.endpoints.コース.シーン
  public String toString();                                // ドメイン.ユースケース
}
```

- 作るのは、`Robustive` の口だけ（コンストラクタは、公開しない）。
- id は、作るときに新しく作る（`UUID`）。決まった id で流すときは `withId`。写しは、`Scenario` を作り直し、もとに `set` で渡してあった委譲を、引き継ぐ。もとの `Usecase` は、変わらない。
- `interactedBy` は、いつも、始めのコンテキスト（か入口）から流す。1 つの `Usecase` を 2 回流してもよい（状態を持ち越さない）。Robustive-ts の `progress` と `currentContext` は、置かない（7 節）。
- `pathOf` と `entryPathOf` は、`static` の形（`Usecase.pathOf(domain, usecase, scene)`）も置く（生成物が、`Usecase` を持たない所から使う）。

### 2.4 `interactedBy` の手順

1. 始めのシーン X を決める。シーンから始めるときは、そのシーン。入口から始めるときは、最初の 1 歩で `scenario.validateEntry(actor, course, sceneName, raw)` を呼び、返ったもの（**権限の確かめより先**。だれに対しても呼ぶ。D-25、D-27）。`validateEntry` が失敗したら（`SceneNotFound`、投げた、`null` を返した）、権限を確かめずに、その失敗で終える（通った並びは空）。
2. 入口から始めて、X が終わりのシーン（`Context#isTerminal()`: goals のシーンか、指示がある）なら、権限を確かめずに（`Authorizer`、`authorize`、`unauthorized` を呼ばずに）、ふつうの成功（`unauthorized() == false`）で終える。通った並びは `[X]`（D-26、D-27）。シーンから始めたときは、X が終わりのシーンでも、権限を確かめる。
3. `register` に渡した `authorizer.canAuthorize(actor, course, sceneName)` と、`scenario.authorize(actor, course, sceneName)` の AND を取る（`Authorizer` が `false` なら、`authorize` は呼ばない。委譲は、表の拒否を覆せない）。名前は、`Usecase` の `course()` と `scene()`。
4. 通らなければ、`scenario.unauthorized(actor, course, sceneName)` を呼ぶ。goals のシーンのコンテキストが返れば、成功（`unauthorized() == true`）で、通った並びは `[X, 返ったもの]`。`null` か、goals でないシーンなら、失敗（`NotAuthorized`）で、通った並びは `[X]`。どちらも、`next` は呼ばない。
5. 通れば、X から、コンテキストが止まるまで、`scenario.next(current, actor)` を呼ぶ。
6. 振る舞いを呼んだ回数（入口を含む。`unauthorized` は含まない）が、上限に着いても止まらなければ、失敗（`StepLimitExceeded`）。
7. 結果を作り、`scenario.complete(result)` を、ちょうど 1 回呼んでから、返す（どの場合も）。

| 起きたこと | 結果 |
| --- | --- |
| goals か、指示のあるコンテキストに着いた | `Success`（`unauthorized() == false`） |
| 入口が、終わりのシーンを返した | `Success`（`unauthorized() == false`）。権限は確かめない。並びは `[X]` |
| 権限が無く、`unauthorized` が goal を返した | `Success`（`unauthorized() == true`）。並びは `[X, goal]`。`complete` を呼ぶ（Robustive-ts 1.5.0 と同じ） |
| 権限が無く、`unauthorized` が `null` か、goals でないシーン | `Failure`（`NotAuthorized`）。並びは `[X]`。`complete` を呼ぶ（**Robustive-ts は、投げて、呼ばない。ここは変えている**） |
| `SceneNotFound` | `Failure`（`NoSuchScene`） |
| `ShouldNotRunHere` | `Failure`（`NotRunHere`） |
| `NotImplementedYet` | `Failure`（`NotImplementedYet`） |
| ほかの `Exception`（委譲が無い、`unauthorized` や `Authorizer` が投げた、を含む） | `Failure`（`BehaviorThrew`）。`InterruptedException` は、割り込みの印を立て直す |
| 上限に着いた | `Failure`（`StepLimitExceeded`） |
| `Error`（メモリが尽きた、など） | 捕まえない。`complete` は呼ばない |
| `complete` が投げた | そのまま出る。結果は返らない |

### 2.5 `interactedByAsync`

新しい仮想スレッド（名前は `robustive-<ドメイン>.<ユースケース>-<id>`）を 1 つ作り、その中で `interactedBy(actor)` を呼び、結果で `CompletableFuture` を完了する。すぐに戻る。`interactedBy` から例外か `Error` が出たときは、`CompletableFuture` を、その例外で完了する。

- **本体で、非同期の型を使ってよいのは、ここだけ。** 振る舞い（`ScenarioDelegate`、`Scenario`）の側には、入れない（層の守りの試験で確かめる）。
- 呼んだスレッドに結び付いたもの（開いているトランザクション、ログの文脈）は、引き継がない。トランザクションは、振る舞いの中で開く。

### 2.6 `InteractResult<S extends Scenes, D>`

```java
public sealed interface InteractResult<S extends Scenes, D> {
  String id();
  String domain();
  String usecase();
  Actor actor();
  List<Context<S, D>> performedScenario();   // 変えられない並び
  Instant startAt();
  Instant endAt();
  Duration elapsed();                        // 単調な時計で測る

  record Success<S, D>(..., boolean unauthorized) implements InteractResult<S, D> { Context<S, D> lastSceneContext(); }
  record Failure<S, D>(..., FailureReason reason) implements InteractResult<S, D> { Optional<Context<S, D>> failedSceneContext(); }
}
```

`failedSceneContext` は、最後に通ったコンテキスト（1 つも通っていなければ、空。入口で失敗したときは空。権限で断ったときは X）。`FailureReason` の顔ぶれは、今のまま。

- `Success#unauthorized()` は、権限が無く、委譲の `unauthorized` が返した goal で終えたとき `true`（record の最後の部品）。ふつうに流れて着いたときと、入口が終わりのシーンを返したときは `false`。

- 結果は、始め方（入口からか、シーンからか）を持たない。要るときは、`Usecase` の `startsFromEntry()`、`course()`、`scene()` を見る。
- `endAt` は、終わりに、時計を読み直した値。`elapsed` は、単調な時計で測るので、`endAt - startAt` と、少し食い違うことがある。

### 2.7 `Actor`

```java
public interface Actor {
  Enum<?> kind();      // 既定の実装は無い。利用側は、戻りの型を狭めて書ける（@Override public ActorKind kind()）
}

@FunctionalInterface
public interface Authorizer {
  boolean canAuthorize(Actor actor, String course, String sceneName);
}
```

`Actor` は、種別（`kind()`）だけを持つ（D-28。前は `isAuthorizedTo` を持っていた。D-23 で消した）。ライブラリは、どの enum かを知らず、`kind` を自分では使わない。読むのは、生成物の `Authorizer`（`instanceof` で、生成物の enum かを確かめてから、`switch` で、種別を漏れなく扱う）。

権限を確かめる口は、`Authorizer`（生成物が、権限の表から作り、`register` に渡す。D-22）と、委譲の `authorize` の 2 つ。`interactedBy` は、流す頭で 1 回だけ、両方の AND を取る（途中で着いたシーンでは、呼ばない）。だれでも通すときは、`(actor, course, sceneName) -> true` と書く（「だれでも通す」の定数は、置いていない）。

### 2.8 `Robustive` と `ScenarioFactory`

```java
@FunctionalInterface
public interface ScenarioFactory<S extends Scenes, D> {
  Scenario<S, D> create(String domain, String usecase, String id);
}

public abstract class Robustive {
  public static final int DEFAULT_STEP_LIMIT = 1_000;
  protected Robustive();                                  // 既定の上限と、系の時計
  protected Robustive(int stepLimit, InstantSource clock);

  // 生成物（R）が、コンストラクタで呼ぶ。同じ名前を 2 回登録したら IllegalStateException。空の名前は IllegalArgumentException。
  // どの引数も null なら NullPointerException（authorizer も。3 引数の形は無い。D-22）
  protected final <S extends Scenes, D> UsecaseFactory<S, D> register(
      String domain, String usecase, ScenarioFactory<S, D> scenarioFactory, Authorizer authorizer);

  // 名前（文字）から引く口は、持たない（生成物の R が、switch で振り分ける。D-20）。登録した名前は、下の 2 つで読める
  public final Set<String> domains();
  public final Set<String> usecasesOf(String domain);

  // 1 つのユースケースの Usecase を作るもの（生成物が使う。ScenarioFactory は Scenario を、UsecaseFactory は Usecase を作る）
  public static final class UsecaseFactory<S extends Scenes, D> {
    public String domain();
    public String usecase();
    public Usecase<S, D> startingWith(S scene);                                   // シーンから
    public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);   // 生の値から（入口から）。型が残る。D-17
    // register に渡した Authorizer も持つ（公開しない）
  }
}
```

## 3. 生成物（雛形）の形

ライブラリには、Proxy に当たる仕組みが無い。補完の効く `R.ドメイン.ユースケース.コース.シーン(値)` は、生成物が、型とメソッドで持つ。生成するのは robustive-harness-ts の `scaffold`（形は、先方の返事 [from-robustive-harness-ts-scaffold-shape.md](../handoff/from-robustive-harness-ts-scaffold-shape.md) で決まった。SPEC の D-15）。利用側の見本（`examples/consumer/`）は、その形に揃えて、手で書いたもの。

**権限まわり（`Authorizer` を作る表、`validateEntry`、`unauthorized`）の、雛形の本物の形は、robustive-harness-ts が、まだ決めていない。** 下の権限まわりの所は、見本の形（ライブラリの口に合わせて、手で書いたもの）。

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
  public record Delegates(Messaging messaging, ...) {                          // ただの record
    public record Messaging(Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations, ...) {}
  }

  /** 名前と生の値から。型の付いたまま、振る舞いを渡す。ドメイン → ユースケースの、入れ子の switch（D-19） */
  public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
      String domain, String usecase, String course, String sceneName, RawValues raw, Delegates delegates);

  public final class Messaging {
    public final ListConversationsCourses listConversations;

    private Messaging(Requirements.Messaging requirements) {
      // 4 つめに、始めてよいかを確かめる関数を渡す（見本では SampleAuthorizer）
      this.listConversationsFactory =
          register("messaging", "listConversations", requirements.listConversations(), new SampleAuthorizer());
      ...
    }
  }
}

// 見本の、始めてよいかを確かめる関数（手で書いたもの。雛形の形は、robustive-harness-ts が決める）
public final class SampleAuthorizer implements Authorizer {
  public boolean canAuthorize(Actor actor, String course, String sceneName) {
    if (!(actor.kind() instanceof SampleActorKind kind)) return false;   // 知らない enum と null は、断る
    return switch (kind) { case NOBODY -> false; case MEMBER -> true; case GUEST -> false; };   // コースとシーンは見ない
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

- シーンの型（sealed interface と record）は、今のまま。ユースケースの sealed interface が `Scenes` を、コースの sealed interface（`Basics` など）が `Scenes.Basic` などを継ぐ（D-29）。ただし、名前の組の定数（`USECASE`）は、持たない。ドメインとユースケースの名前は、`scenario.domain()`、`scenario.usecase()` から取り、場所の文字は `Usecase.pathOf(domain, usecase, scene)` で作る。
- `Requirements` は、ドメインごとの record を並べた record。ドメインの record が、そのドメインのユースケースの `ScenarioFactory` を並べる。どちらも `plain()`（全部、素の `Scenario`）を持ち、外は `with<ドメイン>(UnaryOperator)`、中は `with<Usecase>(factory)` を持つ。どのフィールドも、null を断る。
- コースの型（`<Usecase>Courses`）は、`Robustive.UsecaseFactory` を受ける公開のコンストラクタと、シーンのあるコースごとの中の型（`Basics`、`Alternatives`、`Goals`）を持つ。シーンの無いコースは、置かない。
- 振る舞いの枠（`<Usecase>BehaviorBase`）は、`ScenarioDelegate` を実装し、`next` を、シーンの型への `switch` で、`validateEntry` を、入口の名前への `switch` で振り分ける。アクターは、コンストラクタで持たず、`next` と `validateEntry` の引数で受けて、シーンごとのメソッドと、入口のメソッドに渡す（型は `Actor`。型の引数にしない。プロダクトのアクターの型には、枠か、手で書く側が見分ける。D-15）。
- 手で書く入口のメソッド（`入口_<シーン>(RawValues raw, Actor actor)`）は、アクターと値を確かめて、始めのシーンを作る（D-27）。アクターから取る値（名義など）は、ここで、入口のシーンの record に足す（本文からは取らない）。作れないとき（見本では、名義の無い、サインインしていない人）は、そのことを表すゴール（見本では、サインインを求めるゴールに 401）を返す。
- 見本のアクターは、種別の enum（`SampleActorKind`。サインインしていない人、サインインした人、名義は持つが表が許していない人）を、狭めた型で返す。
- 権限の表は、`R` が `register` に渡す `Authorizer` が引く。見本の枠は、`authorize` を上書きしない（既定の `true`）。
- 行き先を書く所は 2 つ。始めのシーンを作れないときは、入口のメソッド。作れたが、表が許していないときは、手で書く振る舞いが `unauthorized` を上書きして書く（見本の `ListConversationsBehavior` は、ゴール「権限が無い場合_システムはエラー画面を表示する」に 403 を添えて返す）。`unauthorized` を書かなければ、`FailureReason.NotAuthorized`。
- `Delegates` は、ドメインごとの record を並べた record。ドメインの record が、そのドメインのユースケースの、委譲の作り方（`Supplier<ScenarioDelegate<S, D>>`）を並べる。並びと名前は、`Requirements` と同じ。`plain()` や `with…` は、持たない（全部のフィールドを書かせる）。どのフィールドも、null を断る。
- `R` の `usecaseFrom(domain, usecase, course, sceneName, raw, delegates)` は、名前で振り分けて、見つかったユースケースの `UsecaseFactory#usecaseFrom(course, sceneName, raw)` を呼び、その `Supplier` だけを 1 回呼んで、`set` する。ドメインかユースケースが null か、登録に無ければ、空（`Supplier` は呼ばない）。`delegates` が null なら、名前に関わらず `NullPointerException`。ドメインのクラスが、`register` の結果を、`private` のフィールド（`<ユースケース>Factory`）でも持つ。
- HTTP の層から流すユースケースの振る舞いは、次のどちらかで持たせる。
  - `Requirements` で、振る舞いを持つ `Scenario` の作り方を、配線のときに登録する（README の形）。
  - 生成物の `R` の `usecaseFrom` に、`Delegates` を渡す（要求のたびに、委譲を作る形。返る `Usecase` に、指示の型が残る）。
- 全部のユースケースに同じ処理を付けたいとき（ログなど）: `Supplier` を 1 つずつ `ScenarioDelegateWrapper` で包むか、結果だけで足りるなら、`interactedBy` の戻りを、呼んだ所で扱う（1 か所で、全部の委譲を包む口は、無い。D-20 の「覆す条件」）。

```java
R.usecaseFrom(domain, usecaseName, course, sceneName, raw,
    new R.Delegates(new R.Delegates.Messaging(() -> new ListConversationsBehavior(db, session))));
```
- 手本: `examples/consumer/src/main/java/example/`（`R.java`、`SampleAuthorizer.java`、`messaging/ListConversationsCourses.java`、`ListConversationsBehaviorBase.java`、`ListConversationsBehavior.java`、`ListConversationsScenario.java`、`Main.java`）。

## 4. 守ること

- 本体は、JDK だけを読む。
- 振る舞いの側（`Scenario`、`ScenarioDelegate`）に、非同期の型を入れない。入れてよいのは `Usecase#interactedByAsync` の返り値だけ。
- `complete` は、成功でも失敗でも、ちょうど 1 回（`Error` のときを除く）。
- 失敗は、投げずに、結果で返す（`Error` と、`complete` が投げたときを除く）。
- 振る舞いを呼ぶ回数は、上限を超えない。
- 入口（`validateEntry`）は、アクターと生の値を確かめて、始めのシーンを作る。権限の確かめより先に、だれに対しても呼ぶ。
- 入口が終わりのシーンを返したら、権限を確かめずに、ふつうの成功で終える（印は付かない）。シーンから始めたときは、いつも権限を確かめる。
- 入口が返すゴールは、表を通らない。アクターと値の理由のものだけにし、データを引いて返さない。入口に、副作用を書かない（雛形の規約。ライブラリでは止められない）。
- 権限は、`Authorizer` と委譲の `authorize` の AND。`Authorizer` が断れば、`authorize` は呼ばない。委譲は、表の拒否を覆せない。
- `Authorizer` と `authorize` と `unauthorized` に渡す名前は、始めのコースとシーンの名前（入口からなら、外から来た名前）。
- 権限が無く、行き先も無いときも、`complete` を呼ぶ。
- `ScenarioDelegate` にメソッドを足すときは、同じコミットで、`ScenarioDelegateWrapper` にも、中へ回す実装を足す（試験が、漏れを落とす）。
- `R.…シーン(値)` を呼ぶたびに、新しい `Scenario`。1 回の実行の状態を、ほかの実行に持ち越さない。

## 5. Robustive-ts と変えている所

| 所 | Robustive-ts | Java | 理由 |
| --- | --- | --- | --- |
| 同期 | `Promise` | 同期。加えて `interactedByAsync`（仮想スレッド） | 振る舞いを、非同期の型に染めない |
| 権限が無い（行き先が無い） | `unauthorized` が無いか `undefined` を返すと、`ActorNotAuthorizedToInteractIn` で reject。`complete` を呼ばない | 失敗の結果（`NotAuthorized`。並びは `[X]`）。`complete` を呼ぶ | 失敗の扱いを 1 か所に。断ったことを、ログに残す |
| 権限が無い（行き先がある） | `unauthorized` が goal を返すと、`unauthorized: true` の付いた success。`performedScenario` は `[始めようとした scene, goal]`。`complete` を呼ぶ | 同じ（`Success#unauthorized()`。並びは `[X, goal]`。goal かどうかは、コースが goals か、で見る） | 揃えた（D-21、D-25） |
| 権限の表と種別の置き場 | シナリオの `static authorizations`（全 Scenario で必須。kind → course → その kind が始められる scene の名前の並び）と、`IActor` の `readonly kind`（必須）。ライブラリが表を読み、委譲の `authorize` と AND。開始の scene は、その kind が挙げていること。`usecaseFrom` は、表に挙がった scene だけを作る | 生成物が、種別（enum）と表を持ち、表を引く関数（`Authorizer`）を `register` に渡す。ライブラリは、`Authorizer` と委譲の `authorize` の AND を取る。表に無い名前を、作る時点では断らない | 種別を enum のままにし、表の形を、公開の型にしない（D-22） |
| 種別の型 | `IActor.kind` は文字 | `Actor#kind()` は `Enum<?>`（狭めて書ける） | 打ち間違いを型で止め、生成物の `switch` で、種別の漏れをコンパイルに言わせる（D-28） |
| `authorize` の引数 | `authorize(actor, domain, usecase, course, scene)` | 同じ並び（`authorize(actor, domain, usecase, course, sceneName)`） | 揃えた |
| 入口と権限の順 | 入口が無い。値を確かめずにシーンを作り、権限を先に確かめる | `validateEntry`（アクターを受ける）を、権限の確かめより先に、だれに対しても呼ぶ。入口の失敗（知らない名前、壊れた値）は、権限を確かめずに、そのまま返す。入口が終わりのシーンを返したら、権限を確かめず、そのゴールには権限で断った印（`unauthorized`）が付かない | Java は、値とアクターを確かめる前に、シーンの record を作れない（D-25〜D-27） |
| 値が壊れていて、権限が無い | `[X, goal]`（値を確かめない）か、reject | 値の失敗（入口が投げたもの）。権限の答えは出ない | 同上。権限の無い相手にも、値の形が合っているかが、答えから分かる（D-25 の代償） |
| 名前から作る口 | ライブラリの `usecaseFrom(domain, usecase, course, scene, values?, id?, delegateProvider?)`（1.3.0）。名前が型なので、コンパイラが、委譲の型を確かめる | ライブラリには無い。生成物の `R` の `usecaseFrom(domain, usecase, course, sceneName, raw, R.Delegates)` が、`switch` で振り分け、`UsecaseFactory#usecaseFrom` を呼ぶ。id は `withId` | 名前が `String` なので、ライブラリで引くと、型が消える（未検査のキャストが要る）。型の見える生成物で引けば、残る（D-17、D-19、D-20） |
| 生の値の扱い | 最初のコンテキストに、そのまま写す。`delegate.next` の最初の 1 歩で確かめる | 委譲の `validateEntry`（Java だけ。アクターを受ける）が、`RawValues` とアクターから最初のコンテキストを作る | 型の付いていない値を、シーンの record に入れられない |
| コースとシーンの名前が無い | 作る時点で `undefined` | 流したときの失敗（`NoSuchScene`）。権限の無いアクターでも、権限より先に、この失敗 | ライブラリは、シーンの名前を知らない（振る舞いの `validateEntry` が知っている） |
| 上限 | 無い | 1,000 回（変えられる） | 回り続けないための止め |
| `R` の作り | `Proxy`（実行時） | 生成物（型とメソッド） | Java に、同じ仕組みが無い |
| `Scenario` の作り | コンストラクタを登録 | 作り方（`ScenarioFactory`）を登録 | 振る舞いが、DB などの口を持つ |
| `set` の返り値 | 無い | 自分を返す | つなげて書くため |
| 失敗の中身 | `error: Error` | `FailureReason`（sealed） | `switch` で、漏れなく扱う |
| シーンの印 | `Scenes`（`{ basics, alternatives, goals }` の形の型。シーンの値は、そこから導く union） | `Scenes`（印の interface。ユースケースとコースの sealed interface が継ぐ）。印の名前は、Robustive-ts の `Scenes` と揃えた | Java は、型の別名を持たないので、sealed interface で union を表す（D-29） |

## 6. 決まっていないこと

なし。

## 7. 確かめていないこと、置いていないもの

1. 本物の雛形（robustive-harness-ts の `examples/app-java/java/`）を、Gradle で、このライブラリへの依存（座標、`includeBuild`）として組み立てること（先方は、`javac` を直に流して確かめた）。雛形の印の文字と、`Usecase.pathOf` の出力を、1 つずつ照らすこと。
2. Robustive-ts の `progress`（1 歩ずつ進める）、`currentContext`、`keys`（名前を文字で引く口）、`typeGuards` は、置いていない。求めが出たら足す。
3. 仮想スレッドで流したとき、振る舞いの中の JDBC などが、スレッドを止めて困らないか（Java 24 から、`synchronized` で仮想スレッドが留まる問題は直っているはず。確かめていない）。
4. Robustive-ts 1.5.0 は、未公開（先方のブランチ `feature/authorizations`）。5 節に書いた先方の動きは、先方の知らせと文書（と `src/usecase.ts`、`src/actor.ts` の該当の行）から読んだもので、こちらでは、コードを当てて流していない。
5. 雛形（robustive-harness-ts の `scaffold`）と、試作（robustive-java-poc）は、まだ、この形（`Authorizer`、4 引数の `register`、アクターを受ける `validateEntry`、`authorize` の 5 引数、`unauthorized`、`Actor#kind`）に合わせていない。雛形の、表と `Authorizer` の本物の形も、まだ決まっていない。
6. 権限まわりの実装は、ブランチ `feature/authorization` にあり、`main` には入っていない。
