# Robustive-ts でできることを、Java の単純な形で（`R.…シーン(値)` と `trigger`）

最終更新: 2026-12-22（`<Usecase>Delegate` と権限の表の `switch` を、コースとシーンの名前を点でつないだ文字（`course + "." + sceneName`）で引くようにした（D-52））

- 対象: ライブラリの公開の型（`io.github.robustive`）と、生成物（雛形）の形
- もとの決定: [SPEC.md](../SPEC.md) の D-12（流れ）、D-21〜D-29（権限まわり、シーンの印）、D-30〜D-45（組み直し）、D-46（包む口の確かめ）、D-47、D-48（2 回流したとき、権限の確かめの回数）、D-49（指示つきのシーンからの `progress`）、D-51（手本の手書きは、フィールド 3 つ）
- 根拠: [decisions/D-12-align-with-robustive-ts.md](../decisions/D-12-align-with-robustive-ts.md)、[decisions/D-30-robustive-ts-capabilities.md](../decisions/D-30-robustive-ts-capabilities.md)
- 手本: Robustive-ts 1.5.0（未公開。先方のブランチ `feature/authorizations`）の `src/usecase.ts`、`src/actor.ts`
- 正は SPEC。食い違ったら、SPEC を正として、ここを直す

## 1. 流れ

```java
// 1. シーンを選ぶと、流す Usecase が返る（new なし）。new を付けると、シーンの値
Usecase<ListConversations, ResponseDirective> usecase =
    R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();
var scene = new R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();

// 2. 振る舞いを、置き場から引いて渡し、流す（プロダクトの trigger）
DelegateMap delegateMap = BehaviorDelegates.of(deps);   // 雛形が生成する口（3 節）。deps は、ドメインごと、ユースケースごとの依存
delegateMap.requireAll(R.FACTORIES);                                                        // 起動のとき: 入れ忘れの確かめ

public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
  return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
}
```

`R` は型の入れ物で、インスタンスを作らない（D-34）。シーンと同じ名前の static なメソッドを呼ぶたびに、新しい `Usecase`（新しい id）。

外から来た名前と、生の値から始めるとき（HTTP の層）は、生成物の `R.FACTORIES`（`UsecaseFactoryMap`。D-39）。

```java
Optional<Usecase<?, ResponseDirective>> usecase =
    R.FACTORIES.usecaseFrom(domain, usecaseName, course, sceneName, raw);
if (usecase.isEmpty()) return notFound();                       // 404。フロントの中だけのユースケースも、ここ（D-38）
InteractResult<?, ResponseDirective> result = trigger(usecase.get());   // Usecase<?, D> を、キャスト無しで渡せる
// コースかシーンの名前が無いときは、流した結果が、失敗（FailureReason.NoSuchScene）
```

入口から流すと、最初に委譲の `validateEntry` が、生の値の形を確かめて、始めのシーンを作る（雛形の規約では、入口は、来た値の形のチェックだけ。アクターを見ない。名義をシーンに足さない。データを引かない）。値の形が悪いときは、入口が、そのことを表すゴールを返し、権限を確かめずに終える。作れたら、権限（`FACTORY` が持つ `Authorizer` と、委譲の `authorize` の AND）を確かめる。権限が無ければ、委譲の `unauthorized` が返すゴールで終えるか、断る（2.4 節）。名義は、同じ名前のシーンの本体が、アクターから取る。

```java
// サインインしていない人（だれでもない人）が、入口から流す。入口は始めのシーンを作り、表が断り、振る舞いの unauthorized が、アクターを見て、サインインを求めるゴールを返す
// Success。unauthorized() == true。performedScenario は [システムは参加している会話の一覧を取得する, サインインしていない場合_システムはサインインを求める（401）]

// 名義は持つが、表が許していない種別の人（ゲスト）が、同じ入口から流す。表が断り、振る舞いの unauthorized は null（行き先なし。ゴールを返すのは、だれでもない人だけ。雛形の規約の決まり 11）
// Failure（NotAuthorized。見本のサービスは 403）。performedScenario は [システムは参加している会話の一覧を取得する]

// 入口が、値の形が悪いときに返すゴールは、表を通らない（試験の見本 RelayBehavior: value が整数でなければ、値の誤りのゴールに 400）
// Success。unauthorized() == false。performedScenario は [値が整数でない場合_システムは値の誤りを伝える（400）]
```

続きを文脈で包むとき（トランザクションなど。D-41）と、1 歩ずつ進めるとき（D-42）:

```java
usecase.interactedBy(actor, recursive -> transaction.runWithAutoClose(where, recursive));
usecase.progress(actor);          // 1 歩だけ進める。進んだ先を返す
usecase.currentContext();         // 今のコンテキスト
Usecase.currentId();              // 振る舞いの中で、実行の id（D-44）
```

## 2. 型（Robustive-ts との対応）

| Robustive-ts | Java | 役 |
| --- | --- | --- |
| `Robustive`（`new Robustive(requirements)` で `R` を作る） | `Robustive`（static な設定の置き場。インスタンスを作らない） | 振る舞いを呼ぶ回数の上限（`setStepLimit`、`stepLimit`。既定 100）。D-40 |
| `CourseSelector`、中の `ScenarioFactory` | `UsecaseFactory<S, D>`（最上位の型） | ドメインとユースケースの名前と、権限の関数を束ね、`Usecase` を作る（`create(scene)`、`usecaseFrom(course, sceneName, raw)`）。生成物の定数 `FACTORY`。D-35 |
| `R.usecaseFrom`、`R.keys` | `UsecaseFactoryMap<D>` | `FACTORY` の一覧。外から来た名前で引く（`usecaseFrom` は `Optional`）。`domains()`、`usecasesOf()`。生成物の定数 `R.FACTORIES`。D-39 |
| `usecaseFrom` の `delegateProvider` | `DelegateMap` | 振る舞いの置き場。`FACTORY` を鍵に、作り方（`Supplier`）を入れ、`get(usecase)` で型の付いたまま引く。`requireAll(factories)`。D-36 |
| `Usecase`（`UsecaseImple`） | `Usecase<S, D>` | 1 回分のユースケース。`set`、`interactedBy`（包む引数つきも）、`interactedByAsync`、`progress`、`currentContext`、`currentId` |
| `Scenario` | （公開の型ではない） | 振る舞いは、委譲だけ。`Usecase` が委譲を直に持つ（D-31、D-44） |
| `IScenarioDelegate` | `ScenarioDelegate<S, D>` | 委譲。`next`（要る）、`validateEntry`、`authorize`、`unauthorized`、`complete`（任意）。`scenario` の引数は受けない。`validateEntry` は Java だけ |
| `ScenarioDelegateWrapper`（1.4.0） | `ScenarioDelegateWrapper<S, D>` | 委譲を包む土台。5 つのメソッドを、そのまま中へ回す（D-18）。Robustive-ts は `validateEntry` が無いので 4 つ |
| `InteractResult` | `InteractResult<S, D>`（`Success`、`Failure`） | 結果。`Success#unauthorized()`（Robustive-ts 1.5.0 の `unauthorized: true`） |
| `ActorNotAuthorizedToInteractIn` | `ActorNotAuthorized` | `progress` が、権限が無く行き先も無いときに投げる（`interactedBy` は投げない）。D-42 |
| `Scenes` | `Scenes`（印。`Scenes.Basic`、`Scenes.Alternative`、`Scenes.Goal`） | シーンの印。ユースケースの sealed interface が継ぎ、コースの sealed interface が、コースの印を継ぐ。シーンの record は、コースの中（D-29、D-34） |
| `Context` | `Context<S, D>` | シーンと指示 |
| `Courses` | `Course` | 今のまま |
| `IActor` | `Actor` | アクター。`Enum<?> kind()`（要る）と、`canAccessPage(pageId)`（既定 `false`）。D-28、D-43 |
| シナリオの `static authorizations` と、`IActor` の `kind` | `Authorizer` | 「このアクターが、このコースのこのシーンから始めてよいか」を確かめる関数。表と種別は、生成物が持ち、`UsecaseFactory.of` に渡す（D-22） |
| （無い） | `FailureReason`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`、`@Omittable`、`@Discriminator` | Java に固有（今のまま） |

無くなった名前（組み直しで）: 基底クラスとしての `Robustive`、`Robustive#register`、`Robustive.UsecaseFactory`（→ 最上位の `UsecaseFactory`）、`UsecaseFactory#startingWith`（→ `create`）、`Robustive#domains`／`usecasesOf`（→ `UsecaseFactoryMap`）、`Robustive(int, InstantSource)`（時計の差し替え）、`Scenario`、`ScenarioFactory`、生成物の `Requirements`、`Delegates`（record）、`R#usecaseFrom`、コースの型（`<Usecase>Courses`）。

### 2.1 `UsecaseFactory<S extends Scenes, D>`

```java
public final class UsecaseFactory<S extends Scenes, D> {
  // 空の名前は IllegalArgumentException。null は NullPointerException。同じ名前の二重は、ここでは見ない（一覧で見る）
  public static <S extends Scenes, D> UsecaseFactory<S, D> of(String domain, String usecase, Authorizer authorizer);
  public String domain();
  public String usecase();
  public Usecase<S, D> create(S scene);                                             // シーンの値から
  public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw); // 外から来た名前と、生の値から（入口から）
  public String toString();                                                         // ドメイン.ユースケース
}
```

- `create` と `usecaseFrom` は、呼ぶたびに、新しい `Usecase` と id。
- `usecaseFrom` は、コースとシーンの名前を確かめない（入口の無い名前は、流したときの `NoSuchScene`）。`course`、`sceneName`、`raw` が `null` なら `NullPointerException`。

### 2.2 `ScenarioDelegate<S extends Scenes, D>`

```java
public interface ScenarioDelegate<S extends Scenes, D> {
  Context<S, D> next(Context<S, D> to, Actor actor) throws Exception;

  // 入口（Java だけ）。生の値の形を確かめて、始めのシーンを作る。権限の確かめより先に、だれに対しても呼ばれる。
  // 入口の無い名前は SceneNotFound。既定は、どの名前も SceneNotFound（場所は、流れている Usecase から作る）
  default Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw) throws Exception;

  // 始めのコースとシーンの名前を受ける。既定は true（だれでも可）
  default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName) { return true; }

  // 権限が無かったときの行き先。goals のシーンを返せば、成功（unauthorized() == true）で終える。既定は null（行き先なし）
  default Context<S, D> unauthorized(Actor actor, String course, String sceneName) throws Exception { return null; }

  default void complete(InteractResult<S, D> result) {}
}
```

- 振る舞いは、止めて待つ形（同期）で書く。非同期の型を返さない。
- 次のシーンは `Context.just(new ユースケース.コース.シーン(値))`、指示を添えるときは `Context.withDirective(…)`。ドメインとユースケースの名前は、生成物の定数（`FACTORY.domain()`、`FACTORY.usecase()`）。実行の id は `Usecase.currentId()`。
- 決まった失敗は、例外で表す（今のまま）: `SceneNotFound`、`ShouldNotRunHere`、`NotImplementedYet`。
- `validateEntry` の役目は、外から来た生の値の形（型、長さ、id の形など、送られた値だけで決まること）を確かめて、始めのシーンを作ること。アクターは渡る（D-27。雛形の委譲が、手書きのクラスを `of(actor)` で引くため）が、雛形の規約では、入口はアクターを見ない。名義をシーンに足さない（外から受けるシーンは、来た値だけを持つ）。振り分けは、コースとシーンの名前の組で行う（D-37。雛形の委譲は、`switch (course + "." + sceneName)`。D-52）。権限の確かめより先に、だれに対しても呼ばれる。終わりのシーン（ゴールか、指示つき）を返したら、権限を確かめずに、そのシーンで終える。表を通らないので、ここで返すゴールは、値の形が悪いときのものだけにする。データを引かない。副作用を書かない。
- 既定の `validateEntry` を、流れの外で直に呼ぶと `IllegalStateException`（場所を作る `Usecase` が無い）。
- 行き先を書く所は 2 つ: 入口（値の形が悪く、始めのシーンを作れないとき）と、`unauthorized`（作れたが、表か `authorize` が許していないとき。サインインしていない人も、ここ）。入口が返したゴールには、権限で断った印（`unauthorized()`）は付かない。
- `authorize` と `unauthorized` に渡るコースとシーンの名前は、始めのシーンのもの。入口から始めたときは、外から来た名前のまま（`validateEntry` が返したシーンの名前ではない）。
- `unauthorized` が返したもののコースが goals（指示が付いているだけでは、goal としない）なら、行き先として使う。`null` か、goals でないシーンなら、`FailureReason.NotAuthorized`（`progress` では `ActorNotAuthorized`）。投げたときは、`next` が投げたときと同じ扱い。

### 2.3 `Usecase<S extends Scenes, D>`

```java
public final class Usecase<S extends Scenes, D> {
  public static String currentId();        // 流れている実行の id。流れの外は IllegalStateException

  public String id();
  public String domain();
  public String name();                    // ユースケースの名前（Robustive-ts の usecase.name）
  public String course();                  // 始めのコースの名前（入口からなら、外から来たまま）
  public String scene();                   // 始めのシーンの名前（同上）
  public boolean startsFromEntry();
  public Context<S, D> currentContext();   // 今のコンテキスト。入口から作り、まだ入口を呼んでいなければ IllegalStateException

  public Usecase<S, D> withId(String id);                      // id を変えた写し（始めから。委譲は引き継ぐ）
  public Usecase<S, D> set(ScenarioDelegate<S, D> delegate);   // 自分を返す

  public InteractResult<S, D> interactedBy(Actor actor);
  public InteractResult<S, D> interactedBy(Actor actor, Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper);
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(Actor actor);
  public CompletableFuture<InteractResult<S, D>> interactedByAsync(Actor actor, Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>> recursiveWrapper);
  public Context<S, D> progress(Actor actor) throws Exception;

  public String pathOf(Scenes scene);                           // ドメイン.ユースケース.コース.シーン
  public String entryPathOf(String course, String sceneName);   // ドメイン.ユースケース.endpoints.コース.シーン
  public static String pathOf(String domain, String usecase, Scenes scene);
  public static String entryPathOf(String domain, String usecase, String course, String sceneName);
  public String toString();                                     // ドメイン.ユースケース
}
```

- 作るのは、`UsecaseFactory` の口だけ（コンストラクタは、公開しない）。
- 今のコンテキストを持つ（Robustive-ts と同じ）。`interactedBy` と `progress` は、今のコンテキストから進め、進んだ先を今のコンテキストにする。1 つの `Usecase` を、2 つのスレッドから同時に進めない。
- **終わった `Usecase` は、流せない**（D-47）。流して終わりのシーン（ゴールか、指示つき）に着いたもの（`interactedBy` が成功した、`progress` で着いた、入口が終わりのシーンを返した、断られて行き先へ進んだ）に、`interactedBy`／`interactedByAsync` を呼ぶと、`IllegalStateException`（非同期は、`CompletableFuture` が例外で終わる）。`complete` も、包む口も、呼ばない。終わっていない所（`progress` で途中まで進めた、流れが途中で失敗した、権限で断られて `NotAuthorized` で終えた）からは、着いた所から続ける。指示つきのシーンで止まったものは、`progress` で 1 歩進め、進んだ先が終わりのシーンでなければ、また流せる（D-49。2.6 節）。作ったばかりで、始めのシーンが終わりのシーンのもの（まだ流していない）は、流せる（6 節）。始めから流し直すときは、`withId` で写しを作る。
- **権限の確かめは、2 段に分ける**（D-48。Robustive-ts と同じ）。権限の表（`Authorizer`）は、まだ進んでいない（`next` も、`unauthorized` の行き先へも、進んでいない）ときだけ。振る舞いの `authorize` は、`interactedBy`、`interactedByAsync`、`progress` を呼ぶたびに 1 回（入口の 1 歩を除く）。続きを別のアクターで流したときにも、効く。
- `withId` の写しは、始めのシーン（か入口）から作り直す（もとが進んでいても、写しは進んでいない。権限もまだ）。もとに `set` で渡してあった委譲を、引き継ぐ。
- 委譲が無いとき: `next` と `validateEntry` は `IllegalStateException`（文に、ドメインとユースケースを入れる）。`authorize` は `true`（`Authorizer` は、委譲が無くても呼ばれる）。`unauthorized` は `null`。`complete` は何もしない。

### 2.4 `interactedBy` の手順

終わった `Usecase` なら、はじめに `IllegalStateException`（D-47。`complete` も包む口も呼ばない）。ほかのときは:

1. 始めのシーン X を決める。入口から作り、まだ入口を呼んでいなければ、`validateEntry(actor, course, sceneName, raw)` を呼び、返ったもの（**権限の確かめより先**。だれに対しても呼ぶ。D-25、D-27）。`validateEntry` が失敗したら（`SceneNotFound`、投げた、`null` を返した）、権限を確かめずに、その失敗で終える（通った並びは空）。ほかのときは、今のコンテキストが X。
2. 入口が、終わりのシーン（`Context#isTerminal()`: goals のシーンか、指示がある）を返したら、権限を確かめずに（`Authorizer`、`authorize`、`unauthorized` を呼ばずに）、ふつうの成功（`unauthorized() == false`）で終える。通った並びは `[X]`（D-26、D-27）。シーンから始めたときは、X が終わりのシーンでも、権限を確かめる。
3. 権限を確かめる（呼ぶたびに。D-48）。まだ進んでいなければ、`FACTORY` の `authorizer.canAuthorize(actor, course, sceneName)` と、委譲の `authorize(actor, domain, usecase, course, sceneName)` の AND（`Authorizer` が `false` なら、`authorize` は呼ばない。委譲は、表の拒否を覆せない）。進んだあとは、委譲の `authorize` だけ。名前は、まだ進んでいなければ `Usecase` の `course()` と `scene()`（入口からなら、外から来た名前）、進んだあとは、今のコンテキストのコースとシーンの名前。
4. 通らなければ、`unauthorized(actor, course, sceneName)` を、3 と同じ名前で呼ぶ。goals のシーンのコンテキストが返れば、成功（`unauthorized() == true`）で、通った並びは `[X, 返ったもの]`。`null` か、goals でないシーンなら、失敗（`NotAuthorized`）で、通った並びは `[X]`。どちらも、`next` は呼ばない。
5. 通れば、`recursiveWrapper` に、続き（`recursive`）を渡して呼ぶ。続きは、X から、コンテキストが止まるまで `next(current, actor)` を呼び、結果を作り、`complete` を呼んで、結果を返す。
6. 振る舞いを呼んだ回数（入口を含む。`unauthorized` は含まない。`progress` で進めた分は含まない）が、上限（流し始めるときに読んだ `Robustive.stepLimit()`）に着いても止まらなければ、失敗（`StepLimitExceeded`）。
7. どの場合も、`complete` を、ちょうど 1 回呼んでから、返す（`recursiveWrapper` が続きを呼ばなかったときは、`complete` を呼ばずに `IllegalStateException`。2.5 節）。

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

### 2.5 流れを包む引数（`recursiveWrapper`。D-41）

型は `Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>>`（JDK の型）。`interactedBy(actor)` は、`interactedBy(actor, Supplier::get)` と同じ。

- **包む範囲**: 2.4 節の 5〜7（繰り返しと、結果を作って `complete` を呼ぶ所）。Robustive-ts と同じ。
- **包みの外**: 1〜4（`validateEntry`、権限の確かめ、`unauthorized`）。ここで終わるとき（入口が失敗した、入口が終わりのシーンを返した、権限で断られた）は、`recursiveWrapper` を呼ばない。そのときの `complete` は、包みの外で呼ぶ（文脈を当てにできない）。
- `recursiveWrapper` が返したものを、そのまま返す（`recursive` の結果と別のものを返すことは、止めない）。投げたら、そのまま出る。
- **`recursive` は、ちょうど 1 回呼ぶ**（D-46。ライブラリが確かめる）。
  - 2 回め以降の呼び出しは、`recursive` の中で `IllegalStateException`。包む口の中で例外になるので、包む側の後始末（`finally`、`try-with-resources`）を通る。続きはもう流れず、`complete` は 1 回のまま。包む口が、この例外を捕まえて、1 回めの結果を返せば、それがそのまま返る。
  - 1 回も呼ばずに戻ったら、戻ったあとに `IllegalStateException`。続きは流れず、`complete` は呼ばない。今のコンテキストは、X のまま。
  - どちらも、失敗の結果ではなく、例外として出る（`interactedByAsync` では、`CompletableFuture` が、その例外で終わる）。
  - 印は `AtomicBoolean`（包む口が、別のスレッドで `recursive` を呼んでも、印は壊れない。その使い方は、確かめていない）。
  - 包む引数の無い形（`interactedBy(actor)`、`interactedByAsync(actor)`）は、中で 1 回呼ぶので、当たらない。
  - Robustive-ts は確かめない（呼ばなければ流れず、2 回呼べば `complete` が 2 回）。
- `interactedByAsync` では、`recursiveWrapper` も、仮想スレッドの中で走る。呼んだスレッドの `ScopedValue` は、届かない（要るなら、`recursiveWrapper` の中で用意する）。

```java
static final ScopedValue<Transaction> TX = ScopedValue.newInstance();
usecase.interactedBy(actor, recursive -> {
  try (var tx = db.begin()) {
    var result = ScopedValue.where(TX, tx).call(recursive::get);   // 振る舞いと complete から TX.get() で読める
    tx.commitIf(result instanceof InteractResult.Success<?, ?>);
    return result;
  }
});
```

### 2.6 `progress` と `currentContext`（D-42）

- `currentContext()`: 今のコンテキスト。作った直後は、始めのシーン。`progress` や `interactedBy` で進むと、進んだ先。入口から作った直後（まだ `validateEntry` を呼んでいない）は、`IllegalStateException`。
- `progress(actor)`: 1 歩だけ進めて、進んだ先を返す。`complete` は呼ばない。結果は作らない。上限に数えない。失敗は、例外で出る（振る舞いが投げたものを、そのまま。`null` を返したら `NullPointerException`）。
  - 入口から作ったとき: 初めの `progress` は、`validateEntry` を呼んで、始めのシーンを作るだけ（それを返す）。権限の確かめは、その次の 1 歩。入口が終わりのシーンを返したら、権限は確かめない。
  - 今のコンテキストがゴールのシーン（コースが goals。指示の有る無しは問わない）なら、`IllegalStateException`（振る舞いは呼ばない）。指示つきで、ゴールでないシーン（`interactedBy` が止まった所）からは、ほかのシーンと同じに進む（D-49）。
  - 呼ぶたびに、権限を確かめる（D-48。2.4 節の 3 と同じ。表は、まだ進んでいないときだけ。`authorize` は毎回。名前は、そのときの今のコンテキストのもの）。断られたら、`unauthorized` に同じ名前で訊き、`unauthorized` のゴールに進む（それを返す）。ゴールが無ければ、`ActorNotAuthorized` を投げる（進まない）。
  - 通れば、`next` を 1 回呼ぶ。
- `progress` のあとに `interactedBy` を呼ぶと、今のコンテキストから、続きを流す。表（`Authorizer`）は、もう引かない。委譲の `authorize` は、もう 1 回呼ぶ（今のコンテキストの名前で）。通った並びは、今のコンテキストから。`progress` で終わりのシーンに着いたあとは、`interactedBy` も投げる（D-47）。
- **終わった印は、着いた所で付け直す**（D-47、D-49）。`progress` で着いた所が終わりのシーン（ゴールか、指示つき）なら付け、そうでなければ外す。
  - 指示つきで止まった → `progress` → 終わりでない所に着いた: 印を外す。そのあとの `interactedBy`／`interactedByAsync` は、着いた所から続きを流す（通った並びは、着いた所から。`complete` は、その流れで 1 回）。
  - 指示つきで止まった → `progress` → また指示つきか、ゴール: 印は付いたまま（`interactedBy` は投げる。指示つきなら、まだ `progress` で進める）。
  - 断られて、`unauthorized` のゴールへ進んだ: 印は付いたまま。行き先が無く `ActorNotAuthorized` のときは、今のコンテキストも印も変わらない。
  - 指示つきで止まったあと、`progress` を挟まずに `interactedBy` を呼ぶと、D-47 のとおり投げる。

### 2.7 実行の id（`Usecase.currentId()`。D-44）

`interactedBy`（`interactedByAsync` では、仮想スレッドの中）と `progress` が、流れている間、`ScopedValue` に、流している `Usecase` を結び付ける。`validateEntry`、`authorize`、`unauthorized`、`next`、`complete`、`Authorizer`、`recursiveWrapper` の中から読める。流れの外で呼ぶと `IllegalStateException`。振る舞いの中で、別のユースケースを流すと、その間は、内側の id（戻ると、外側の id）。振る舞いが、自分で別のスレッドを起こすと、そこでは読めない。

### 2.8 `interactedByAsync`

新しい仮想スレッド（名前は `robustive-<ドメイン>.<ユースケース>-<id>`）を 1 つ作り、その中で `interactedBy(actor, recursiveWrapper)` を呼び、結果で `CompletableFuture` を完了する。すぐに戻る。例外か `Error` が出たときは、`CompletableFuture` を、その例外で完了する。

- **本体で、非同期の型を使ってよいのは、ここだけ。** 振る舞い（`ScenarioDelegate`）の側には、入れない（層の守りの試験で確かめる）。

### 2.9 `InteractResult<S extends Scenes, D>`

```java
public sealed interface InteractResult<S extends Scenes, D> {
  String id();
  String domain();
  String usecase();
  Actor actor();
  List<Context<S, D>> performedScenario();   // 変えられない並び
  Instant startAt();                         // 系の時計で、その場で読む
  Instant endAt();                           // 同上
  Duration elapsed();                        // 単調な時計で測る

  record Success<S, D>(..., boolean unauthorized) implements InteractResult<S, D> { Context<S, D> lastSceneContext(); }
  record Failure<S, D>(..., FailureReason reason) implements InteractResult<S, D> { Optional<Context<S, D>> failedSceneContext(); }
}
```

`failedSceneContext` は、最後に通ったコンテキスト（入口で失敗したときは空。権限で断ったときは X）。`FailureReason` の顔ぶれは、今のまま。時計の差し替えは無い（D-40）。試験は、時刻そのものではなく、前後の関係で確かめる。

### 2.10 `Actor` と `Authorizer`

```java
public interface Actor {
  Enum<?> kind();                                               // 要る。利用側は、戻りの型を狭めて書ける
  default boolean canAccessPage(String pageId) { return false; }   // 既定は、見せない。ライブラリは呼ばない（D-43）
}

@FunctionalInterface
public interface Authorizer {
  boolean canAuthorize(Actor actor, String course, String sceneName);
}
```

実装が要るのは `kind()` だけなので、仮のアクターは `Actor actor = () -> ActorKind.member;` と書ける（試験用の型は、ライブラリに置かない）。

権限を確かめる口は、`Authorizer`（生成物が、権限の表から作り、`UsecaseFactory.of` に渡す。D-22）と、委譲の `authorize` の 2 つ。だれでも通すときは、`(actor, course, sceneName) -> true`。

### 2.11 `DelegateMap`（D-36）

```java
public final class DelegateMap {
  public static Builder builder();
  public <S extends Scenes, D> ScenarioDelegate<S, D> get(Usecase<S, D> usecase);
  public void requireAll(UsecaseFactoryMap<?> factories);

  public static final class Builder {
    public <S extends Scenes, D> Builder put(UsecaseFactory<S, D> factory, Supplier<ScenarioDelegate<S, D>> supplier);
    public DelegateMap build();
  }
}
```

- 鍵は、`FACTORY` そのもの（同じ名前で束ねた別の `UsecaseFactory` は、別の鍵）。`put` で、鍵の `S`、`D` と作り方の型を合わせる（合わなければ、コンパイルが止まる）。キャストは、`get` の中の 1 か所だけ。
- 作ったあとは、変えられない（`build` は写しを作る。作り手に、あとから入れても、作ったものは変わらない）。
- 同じ鍵を 2 回入れたら、`IllegalArgumentException`。
- `get` は、呼ぶたびに、作り方を 1 回呼んで、返す。入っていなければ、`IllegalStateException`（文に `ドメイン.ユースケース`）。作り方が `null` を返したら、`NullPointerException`。
- `requireAll` は、一覧の全部が入っているかを確かめ、足りなければ、全部を挙げて `IllegalStateException`。

### 2.12 `UsecaseFactoryMap<D>`（D-39）

```java
public final class UsecaseFactoryMap<D> {
  @SafeVarargs public static <D> UsecaseFactoryMap<D> of(UsecaseFactory<?, D>... factories);
  public Optional<Usecase<?, D>> usecaseFrom(String domain, String usecase, String course, String sceneName, RawValues raw);
  public Set<String> domains();
  public Set<String> usecasesOf(String domain);
}
```

- 中は、`FACTORY` の名前（`domain()`、`usecase()`）を鍵にした `Map`。並べた順が、名前の一覧の順。作ったあとは、変えられない。
- 同じドメインとユースケースの名前が 2 つあれば（同じ `FACTORY` を 2 回並べても）、`IllegalArgumentException`（生成物の `R` では、クラスを読み込むとき）。
- `usecaseFrom`: ドメインかユースケースの名前が `null` か、一覧に無ければ、空（投げない）。見つかれば、その `FACTORY` の `usecaseFrom(course, sceneName, raw)`（このとき `null` は `NullPointerException`）。返る `Usecase<?, D>` は、型引数つきの `trigger` に、キャスト無しで渡せる（見本の試験で確かめた）。
- `domains()`、`usecasesOf(domain)` は、変えられない写し。知らないドメインと `null` は、空。

### 2.13 `Robustive`（D-40）

```java
public final class Robustive {
  public static final int DEFAULT_STEP_LIMIT = 100;
  public static void setStepLimit(int stepLimit);   // 1 未満は IllegalArgumentException
  public static int stepLimit();
}
```

上限は、どこからでも変えられる 1 つの値。`interactedBy` が流し始めるときに 1 回読む（流している途中で変えると、次に流すものから効く）。試験で変えたら、終わりに戻す。

## 3. 生成物（雛形）の形

ライブラリには、Proxy に当たる仕組みが無い。補完の効く `R.ドメイン.ユースケース.コース.シーン(値)` は、生成物が、型の入れ子と static なメソッドで持つ（D-34）。生成するのは robustive-harness-ts の `scaffold`（形の正は、先方の `docs/specifications/scaffold-java.md` の 6 節と、`examples/app-java/java/`）。利用側の見本（`examples/consumer/`）と、試験の見本（`src/test/java/io/github/robustive/sample/`）は、その形に揃えて、手で書いたもの（道具の出力そのものではない。生成物に当たるファイルの頭に、そう書いた）。違うのは、パッケージの分け方（先方は domain と application の 2 つのモジュール。利用側の見本は、1 つのモジュールのまま、層ごとのパッケージ `domain`、`dependencies`、`implementation`、`presentation` に分ける（D-50）。試験の見本は 1 つのパッケージ）と、名前（見本のドメインとユースケース）。

```java
// R.java（生成物）。インスタンスを作らない。ドメインごとに 1 行
public final class R {
  private R() {}

  /** ドメイン messaging */
  public interface Messaging extends ListConversationsUsecase {}

  public static final UsecaseFactoryMap<ResponseDirective> FACTORIES =
      UsecaseFactoryMap.of(Messaging.ListConversations.FACTORY);
}

// ユースケースごとに 1 ファイル（生成物）。外側は、名前を運ぶだけの入れ物
public interface ListConversationsUsecase {
  sealed interface ListConversations extends Scenes {
    UsecaseFactory<ListConversations, ResponseDirective> FACTORY =
        UsecaseFactory.of("messaging", "listConversations", ListConversationsAuthorizer::canAuthorize);

    sealed interface Basics extends ListConversations, Scenes.Basic {
      record システムは参加している会話の一覧を取得する() implements Basics {}   // 来た値だけを持つ（本文を読まないので、項目なし。名義は持たない）

      static Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
        return FACTORY.create(new システムは参加している会話の一覧を取得する());
      }
    }

    sealed interface Goals extends ListConversations, Scenes.Goal { … }
  }
}

// 始めてよいかを確かめる関数（生成物。ユースケースごと。元は、定義の static authorizations）
public final class ListConversationsAuthorizer {
  private ListConversationsAuthorizer() {}

  public static boolean canAuthorize(Actor actor, String course, String sceneName) {
    if (!(actor.kind() instanceof ActorKind kind)) {
      return false;
    }
    return switch (kind) {
      case member ->
          switch (course + "." + sceneName) {
            case "basics.ユーザは会話の一覧を開く", "basics.システムは参加している会話の一覧を取得する" -> true;
            default -> false;
          };
      case nobody, guest -> false;
    };
  }
}

// 振る舞いの表（生成物）。ドメインごとに入れ子の Deps を受けて、DelegateMap を返す
public final class BehaviorDelegates {
  public record Deps(Messaging messaging) {
    public record Messaging(ListConversationsBehavior.Deps listConversations) { … }
  }

  public static DelegateMap of(Deps deps) {
    return DelegateMap.builder()
        .put(
            R.Messaging.ListConversations.FACTORY,
            () ->
                new ListConversationsDelegate(
                    actor -> new ListConversationsBehavior(deps.messaging().listConversations(), actor)))
        .build();
  }
}
```

- `R.Messaging.ListConversations` と、`ListConversationsUsecase.ListConversations` は、同じ 1 つの型（試験で確かめた）。
- アクターの種別は、生成物の enum `ActorKind`（定数は、定義の鍵のまま。見本は `nobody`、`member`、`guest`）。プロダクトのアクター（見本の `SampleActor`）が、`kind()` で返す。
- `<Usecase>Authorizer` は、種別ごとに、並びにあるコースとシーンの名前の組だけを許す。並びは、basics と alternatives のシーンだけ（goals から始めることは、許せない）。ライブラリの試験のうち、goals のシーンから始めて通ることを確かめるものは、だれでも通す表（`(actor, course, sceneName) -> true`）を `UsecaseFactory.of` に渡して作る。
- ライブラリは、コースが違えば、同じ名前のシーンを置ける（D-37。試験の見本 `RelayUsecase`: basics と alternatives に「システムは値を確かめる」）。委譲は、シーンの型への `switch` と、入口のコースとシーンの名前の組への `switch` で振り分ける（名前だけで引かない）。ただし、定義の側では、シーンの名前は、シナリオの全体で 1 つ（D-51）なので、雛形の形（手書きのフィールドに、シーンの名前のメソッドを並べる）では、これを書けない。試験の見本 `RelayBehavior` は、`ScenarioDelegate` を直に実装した、試験の計器（`CountdownBehavior` と同じ流儀）。
- 道具が毎回作る委譲（`<Usecase>Delegate`。`final`）が、`ScenarioDelegate` を実装し、`scenario` の引数を受けない。場所の文字は `Usecase.pathOf(DOMAIN, USECASE, scene)`（`DOMAIN`、`USECASE` は `FACTORY` から読む定数）。中に、手で書くメソッドの interface を 3 つ持つ: バックエンドのシーン（`Scenes`。basics と alternatives のシーンを、コースで分けずに並べる）、入口（`Endpoints`）、権限で断られたときの行き先（`Unauthorized`。メソッドは `default` で `null`）。バックエンドのシーンが無ければ、`Scenes` を作らない。入口の無いユースケースには、`Endpoints`、`Unauthorized`、`validateEntry`、`unauthorized` が無い（実行の仕組みの既定）。
- 入口のメソッドは、生の値（`RawValues`）でなく、入口ごとの読み手（`Endpoints` の中の入れ子の `final class 入口の値_<シーン>`）を受ける。読み手は、入口の型の項目ごとに `<項目>()`（文字は `Optional<String>`、整数は `Optional<Long>`、真偽は `Optional<Boolean>`、ほかは `RawValue`）、`has_<項目>()`、`isNull_<項目>()` を持つ。コンストラクタは、パッケージの中に見える（委譲と、同じパッケージの試験が作る）。
- `just`、`withDirective`、`withStatus`（指示に `responseWith` があるとき）は、委譲の `public static`。手書きは、static に読み込む。
- 手で書くクラス（`<Usecase>Behavior`）は、何も継がない `final` のクラス。コンストラクタは `(Deps deps, Actor actor)`。`public final` のフィールド 3 つ（`endpoints = new Endpoints() {…}`、`unauthorized = new Unauthorized() {…}`、`scenes = new Scenes() {…}`。この順。コースで分けない。無いものは書かない）に、その場で書くクラス（無名のクラス）を入れ、その中から、外の `deps`、`actor`、助けのメソッドを、じかに使う。メソッドの名前は、どこでも、シーンの名前そのまま。シーンのメソッドの引数は、シーンの record の項目をばらしたもの（項目が無ければ、引数なし）。アクターは、引数に無い。シーンの型は、いつも `<Usecase>.<コース>.<シーン>` と書く（コースの型を読み込まない。シーンを作る式は、コースつきのまま。雛形の規約の決まり 3）。
- 委譲のコンストラクタは `(Function<Actor, <Usecase>Behavior> create)`。`next` は、枝ごとに `of(actor).scenes.<シーン>(s.<項目>()…)`（record を丸ごと受けて、アクセサで渡す）。フロントのシーンは `ShouldNotRunHere`、goals は `IllegalStateException`（この 2 つの枝は、手書きを作らない）。`validateEntry` は `of(actor).endpoints.<シーン>(new Endpoints.入口の値_<シーン>(raw))`、`unauthorized` は `of(actor).unauthorized.<シーン>()`（どちらも、`switch (course + "." + sceneName) { case "basics.<シーン>" -> … }` で、コースとシーンの名前を点でつないだ文字で引く。権限の表 `<Usecase>Authorizer` の `switch` も、同じ形。D-52。コースだけ違う入口は、無いシーン（`NoSuchScene`。見本のサービスでは 404））。`of(actor)` は、アクターが同じ（同じインスタンス。`==`）あいだ、1 つを使い回し、違えば作り直す。作ったものとアクターの組を 1 つのフィールド（`volatile Held held`）に持ち、フィールドは 1 回だけ読んで、取り出したものを使う（同じ委譲に、別のスレッドから別のアクターが来ても、取り違えない）。

```java
// 道具が毎回作る
public final class ListConversationsDelegate implements ScenarioDelegate<ListConversations, ResponseDirective> {
  public interface Scenes {   // basics と alternatives のシーン（コースで分けない）
    Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() throws Exception;
  }
  // 入口は、来た値の形のチェックだけ（アクターも口の束も使わない。雛形の規約の決まり 9）
  public interface Endpoints {
    Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(入口の値_システムは参加している会話の一覧を取得する raw) throws Exception;
    final class 入口の値_システムは参加している会話の一覧を取得する { … }   // 入口の型の項目ごとのメソッド
  }
  public interface Unauthorized {
    default Context<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() throws Exception { return null; }
  }
  public ListConversationsDelegate(Function<Actor, ListConversationsBehavior> create) { … }
  // next: switch (to.scene()) { case ListConversations.Basics.システムは参加している会話の一覧を取得する s -> of(actor).scenes.システムは参加している会話の一覧を取得する(); … }
  public static Context<ListConversations, ResponseDirective> just(ListConversations scene) { … }
  public static Context<ListConversations, ResponseDirective> withStatus(ListConversations.Goals goal, long statusCode) { … }
}

// 手書き
public final class ListConversationsBehavior {
  public ListConversationsBehavior(Deps deps, Actor actor) { … }
  public final Endpoints endpoints = new Endpoints() { … };
  public final Unauthorized unauthorized = new Unauthorized() { … };   // ゴールを返すのは、だれでもない人のときだけ。ほかは null
  public final Scenes scenes = new Scenes() { … };
}
```

- フィールドの初期化子は、コンストラクタの本体より先に走る。フィールドの中で `deps`、`actor` を使うのは、メソッドの中だけにする（初期化子の中でじかに読むと、まだ `null`）。雛形は、これを、手書きのクラスの javadoc に書く。
- 手で書くクラスは、ユースケースごとに 1 つ（委譲が、その名前でじかに読む）。手本では、骨組みのままのもの（各メソッドが印 `NotImplementedYet` を投げ、その前に、進む先を注釈で並べる）を、書いてあるものと並べるために、別のパッケージ（`skeleton`）に置き、そこに委譲の写し（パッケージだけが違う）も置く。生成物の `BehaviorDelegates` は、書いてあるほうの名前でじかに作るので、骨組みの表は、`DelegateMap.builder()` で直に組む。利用側の見本には、雛形の試験の骨組み（`ListConversationsBehaviorTest`。読み手を `RawValues.empty()` で作り、入口を直に呼ぶと `NotImplementedYet`）も置いた。
- 手で書く入口（`endpoints.<シーン>(入口の値_<シーン> raw)`）は、来た値の形を確かめて、通れば、同じ名前のシーンを作って進む（雛形の規約の決まり 9）。アクターを見ない。`deps` を使わない。名義をシーンに足さない。データを引かない。副作用を書かない。骨組みの入口のメソッドには、雛形が、そのことを注釈で 1 行書く。値の形が悪いときは、そのことを表すゴール（試験の見本 `RelayBehavior` では、`value` が整数でなければ、値の誤りのゴールに 400）を返してよい。そのため、戻りの型は、シーンでなく `Context`（指示を添えられる）。
- 名義と権限は、同じ名前のシーンの本体（`scenes.<シーン>()`）が、アクターから取り、データを引いて確かめる。見本では、本体が、アクターの名義（会員の id）で一覧を引く。
- 行き先を書く所は 2 つ。値の形が悪いときは、入口。表が許していないときは、`unauthorized.<シーン>()`（`default` で、既定は `null`）。ゴールを返すのは、だれでもない人（サインインしていない人）が断られたときだけ。ほかの種別は `null` を返し、権限なしの失敗（`NotAuthorized`）で終える（雛形の規約の決まり 11。そのためのエラー画面のゴールを、定義に置かない）。見本は、アクターの種別が `nobody` のときだけ、サインインを求めるゴールに 401 を添えて返す（`unauthorized() == true`）。ゲストは `null`（見本のサービスは、権限なしの失敗を 403 で返す）。委譲の `unauthorized(actor, course, sceneName)` が、コースと名前の組（点でつないだ文字）で振り分ける（D-52）。行き先があるのは、入口のあるシーンだけで、ほかの名前は `null`（行き先なし）。
- 全部のユースケースに同じ処理を付けたいとき（ログなど）: 置き場に入れる作り方を、1 つずつ `ScenarioDelegateWrapper` で包む（`() -> wrap(new <Usecase>Delegate(actor -> new <Usecase>Behavior(deps, actor)))`）。生成物の `BehaviorDelegates` は包まないので、包むときは、表を `DelegateMap.builder()` で組む。
- 試験の見本の `BehaviorDelegates` には、sample.countdown と sample.relay が載らない（試験の計器 `CountdownBehavior`、`RelayBehavior` は、振る舞いを委譲そのものとして 1 つで書いたので、雛形の形の Delegate を持たない）。そのため、それで作った表は、`requireAll(R.FACTORIES)` で、sample.countdown と sample.relay だけが足りない（試験で確かめた）。生成物の形の委譲が、手で書くクラスを、アクターごとに作り直すことは、messaging.listConversations で確かめる（`GeneratedDelegateTest`）。
- フロントの中だけのユースケースは、`FACTORY` を作らず、一覧にも載せない（D-38）。名前で叩かれたら、空（404）。
- 手本: `examples/consumer/src/main/java/example/`（`domain/usecases/R.java`、`domain/usecases/messaging/ListConversationsUsecase.java`、`ListConversationsAuthorizer.java`、`domain/actors/ActorKind.java`、`domain/repositories/ConversationQuery.java`、`dependencies/InMemoryConversationQuery.java`、`implementation/behaviors/BehaviorDelegates.java`、`CompletionRecorder.java`、`implementation/behaviors/messaging/ListConversationsDelegate.java`、`ListConversationsBehavior.java`、`implementation/behaviors/messaging/skeleton/`、`presentation/Service.java`（`trigger` と、名前で始める入口。見つからなければ 404）、`presentation/Main.java`）。層の向きは、見本の試験 `LayerRulesTest`（ArchUnit）が守る。

## 4. 守ること

- 本体は、JDK だけを読む。
- 振る舞いの側（`ScenarioDelegate`）に、非同期の型を入れない。入れてよいのは `Usecase#interactedByAsync` の返り値だけ。
- `complete` は、`interactedBy` の 1 回で、ちょうど 1 回（`Error` のときと、`recursiveWrapper` が続きを呼ばなかったとき（0 回。例外になる）を除く）。`progress` では呼ばない。
- 失敗は、`interactedBy` では、投げずに、結果で返す（`Error` と、`complete` か `recursiveWrapper` が投げたとき、`recursive` を呼ばなかった／2 回以上呼んだときを除く）。`progress` では、例外で出る。
- 振る舞いを呼ぶ回数は、上限を超えない。
- 入口（`validateEntry`）は、生の値の形を確かめて、始めのシーンを作る。権限の確かめより先に、だれに対しても呼ぶ。
- 入口が終わりのシーンを返したら、権限を確かめずに、ふつうの成功で終える（印は付かない）。シーンから始めたときは、いつも権限を確かめる。
- 入口が返すゴールは、表を通らない。値の形が悪いときのものだけにする。入口は、アクターを見ない、名義を足さない、データを引かない、副作用を書かない（雛形の規約。ライブラリでは止められない）。
- 権限は、`Authorizer` と委譲の `authorize` の AND。`Authorizer` が断れば、`authorize` は呼ばない。委譲は、表の拒否を覆せない。表は、まだ進んでいないときだけ。`authorize` は、流すたびに（`progress` も）1 回。
- `Authorizer` と `authorize` と `unauthorized` に渡す名前は、まだ進んでいなければ始めのコースとシーンの名前（入口からなら、外から来た名前）、進んだあとは今のコンテキストのもの。
- 終わった `Usecase` は、流せない（`IllegalStateException`）。
- 権限が無く、行き先も無いときも、`interactedBy` は `complete` を呼ぶ。
- 入口、権限、`unauthorized` は、`recursiveWrapper` の外。
- シーンは、コースと名前の組で指す。名前だけで引かない。
- `ScenarioDelegate` にメソッドを足すときは、同じコミットで、`ScenarioDelegateWrapper` にも、中へ回す実装を足す（試験が、漏れを落とす）。

## 5. Robustive-ts と変えている所

| 所 | Robustive-ts | Java | 理由 |
| --- | --- | --- | --- |
| 同期 | `Promise` | 同期。加えて `interactedByAsync`（仮想スレッド） | 振る舞いを、非同期の型に染めない |
| `R` | `new Robustive(requirements)` のインスタンス。`Proxy` で `R.ドメイン.ユースケース.コース.シーン` を作る | 型の入れ物（インスタンスを作らない）。ユースケースごとの入れ物を継ぎ、static なメソッドで `Usecase` を作る。型は大文字始まり | Java に、型の計算と `Proxy` が無い。道を 1 本にする（D-33、D-34） |
| 振る舞いの渡し方 | `Scenario` を継ぐ形と、`usecase.set(delegate)` の両方 | `set(delegate)` だけ。`Scenario` は公開しない | 部品を減らす（D-31。C2 を落とした） |
| 委譲のメソッドの引数 | 最後に `scenario` | `scenario` を受けない。id は `Usecase.currentId()`、名前は `FACTORY` | 実物では、名前しか使っていない（D-44） |
| 名前から作る口 | `R.usecaseFrom(domain, usecase, course, scene, values?, id?, delegateProvider?)` | `R.FACTORIES.usecaseFrom(domain, usecase, course, sceneName, raw)`（`Optional`）。振る舞いは `DelegateMap` から引いて `set`。id は `withId` | 置き場を、作る口と分ける（D-36、D-39） |
| 権限が無い（行き先が無い） | `ActorNotAuthorizedToInteractIn` で reject。`complete` を呼ばない | `interactedBy` は失敗の結果（`NotAuthorized`。並びは `[X]`）。`complete` を呼ぶ。`progress` は `ActorNotAuthorized` を投げる（TS と同じ） | 失敗の扱いを 1 か所に。断ったことを、ログに残す |
| 権限が無い（行き先がある） | `unauthorized: true` の success。`[始めようとした scene, goal]`。`complete` を呼ぶ | 同じ | 揃えた（D-21、D-25） |
| `unauthorized` が投げた | `ActorNotAuthorizedToInteractIn` に包んで reject | `next` が投げたときと同じ種類の失敗（`progress` では、そのまま出る） | 骨組みの、まだ書いていない行き先が、印で分かる |
| 権限の表と種別の置き場 | シナリオの `static authorizations` と `IActor.kind`。ライブラリが表を読む | 生成物が、種別（enum）と表を持ち、`Authorizer` を `UsecaseFactory.of` に渡す | 種別を enum のままにし、表の形を、公開の型にしない（D-22） |
| 権限の確かめの回数 | `progress` と `interactedBy` のたびに、委譲の `authorize` を呼ぶ（表は、進んだあとは、種別の鍵だけ） | 同じ: 委譲の `authorize` は、流すたびに（入口の 1 歩を除く）。表（`Authorizer`）は、まだ進んでいないときだけ（進んだあとは、引かない） | 揃えた（D-48） |
| 終わった `Usecase` を、もう 1 回流す | すぐ成功で返り、`complete` を、もう 1 回呼ぶ | `IllegalStateException`。`complete` も包む口も呼ばない。指示つきで止まったものは、`progress` で終わりでない所へ進めれば、また流せる | 2 回流すのは、ふつうは書き間違いで、`complete` の記録が重なる（D-47、D-49） |
| ゴールのシーンで `progress` | 振る舞いの `next` を呼ぶ | `IllegalStateException`（振る舞いは呼ばない） | ゴールは進む先が無いので、呼び間違いを早く出す（D-49） |
| 指示つきで、ゴールでないシーンで `progress` | 振る舞いの `next` を呼ぶ | 同じ（`authorize` を確かめ、`next` を 1 回） | 揃えた（D-49） |
| 種別の型 | `IActor.kind` は文字 | `Actor#kind()` は `Enum<?>` | 打ち間違いを型で止める（D-28） |
| `canAccessPage` | 任意のメソッド（無ければ呼べない） | 既定の実装つき（既定 `false`） | 書き忘れたときに、閉じている側に倒す（D-43） |
| 入口と権限の順 | 入口が無い。権限が先 | `validateEntry`（アクターを受ける）を、権限の確かめより先に、だれに対しても呼ぶ | Java は、値とアクターを確かめる前に、シーンの record を作れない（D-25〜D-27） |
| 入口から作った直後の `currentContext` | 始めのシーン（値をそのまま写したもの） | `IllegalStateException`。初めの `progress` が、入口を呼ぶだけの 1 歩 | 型の付いていない値を、シーンの record に入れられない |
| 包む引数の型 | `(recursive: () => Promise<R>) => Promise<R>` | `Function<Supplier<R>, R>` | JDK の型で足りる（D-41） |
| 包む口が `recursive` を呼ぶ回数 | 確かめない（呼ばなければ流れず `complete` も無し。2 回なら `complete` が 2 回） | ちょうど 1 回を確かめる。0 回、2 回以上は `IllegalStateException` | `complete` を 1 回呼ぶことが、黙って崩れない（D-46） |
| 上限 | 無い | 既定 100（`Robustive.setStepLimit` で上書き） | 回り続けないための止め（D-40） |
| 時計 | その場で読む | その場で読む（差し替えは無い） | 揃えた（D-40） |
| `set` の返り値 | 無い | 自分を返す | つなげて書くため |
| 失敗の中身 | `error: Error` | `FailureReason`（sealed） | `switch` で、漏れなく扱う |
| シーンの印 | `Scenes`（`{ basics, alternatives, goals }` の形の型） | `Scenes`（印の interface）。シーンの record は、コースの interface の中 | Java は、型の別名を持たないので、sealed interface で union を表す（D-29、D-34） |

## 6. 決まっていないこと

SPEC に書いていない判断を、実装で置いた所（決めたら、SPEC に書き、ここを直す）。組み直しで裁量で決めた細部は、SPEC の D-45。

1. 「終わった `Usecase`」（D-47）の範囲。D-47 の字面は「今のコンテキストが終わりのシーン」だが、作ったばかりで、始めのシーンが終わりのシーンのもの（`R.….Goals.シーン(値)`。まだ流していない）を投げると、D-26 の「シーンから始めたときは、始めのシーンが終わりのシーンでも、権限を確かめる」と、ぶつかる。今は、「流して（`interactedBy` の成功か、`progress`）終わりのシーンに着いたもの」だけを、終わったものとした。作ったばかりのものは、1 回だけ流せる（権限を確かめて、そのシーンで終える）。

## 7. 確かめていないこと、置いていないもの

1. 本物の雛形（robustive-harness-ts の `examples/app-java/java/`）を、Gradle で、このライブラリへの依存（座標、`includeBuild`）として組み立てること（先方は、`javac` を直に流して確かめた）。雛形の印の文字と、`Usecase.pathOf` の出力を、1 つずつ照らすこと。
2. Robustive-ts の `keys`（名前を文字で引く口）、`typeGuards` は、置いていない。求めが出たら足す。
3. 仮想スレッドで流したとき、振る舞いの中の JDBC などが、スレッドを止めて困らないか（Java 24 から、`synchronized` で仮想スレッドが留まる問題は直っているはず。確かめていない）。
4. Robustive-ts 1.5.0 は、未公開（先方のブランチ `feature/authorizations`）。5 節に書いた先方の動きは、先方の知らせと文書（と `src/usecase.ts`、`src/actor.ts` の該当の行）から読んだもので、こちらでは、コードを当てて流していない。
5. 試作（robustive-java-poc）は、まだ、組み直しの形（D-33〜D-44）に合わせていない。雛形（robustive-harness-ts の `scaffold`）の出す形には、手本を揃えた（3 節）が、雛形の出力そのものを、このライブラリの試験で流してはいない（1 の項）。
6. 権限まわりの実装と、組み直しは、`main` には入っていない（権限まわりは `feature/authorization`、組み直しは `feature/restructure`）。
7. エディタの補完が、入れ物を通した型（`R.Messaging.ListConversations.Basics.…`）でも効くか（コンパイルと実行は、見本と試験で確かめた）。
8. 包む口が、別のスレッドで `recursive` を呼ぶ使い方（D-46 の測っていないもの。印は `AtomicBoolean` にした）。
9. `ScopedValue` で文脈を用意する包む口を、実際のトランザクション（DB）と組み合わせること（試験は、`ScopedValue` の値が振る舞いと `complete` に届くことまで）。
10. 試作と、雛形の見本で、100 歩を超えるシナリオがあるか（D-40 の測っていないもの）。
11. 指示つきのシーンで止まったあと、`progress` で進めて `interactedBy` で続ける使い方（D-49 の測っていないもの。inspector、prototype-boilerplate、試作のどれも、まだ使っていない）。試験は、見本（数を数える）で、1 歩進めて続きを流すこと、また止まること、断られたことまで。
12. 入口が、指示つきで、ゴールでないシーンを返したあとの `progress`（D-49）。まだ進んでいないので、D-48 の字面どおり、表（`Authorizer`）を、入口の名前で引く。試験は、置いていない。
