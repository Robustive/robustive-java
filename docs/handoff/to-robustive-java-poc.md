# 指示書: `java/robustive` を、手元の robustive-java に切り替える（robustive-java-poc 向け）

最終更新: 2026-12-17（ライブラリの、名前から引く口 `Robustive#usecaseFrom` と `DelegateProvider` を消したのに合わせた。D-20）

- 宛先: robustive-java-poc のリポジトリで作業するエージェント
- 出した所: robustive-java のセッション（`git@github.com:Robustive/robustive-java.git`。まだ push も公開もしていない。ユーザーの手元では `robustive-java-poc` の隣の `robustive-java/`）
- 読んだ試作のコード: `f201670` の `java/`（ビルドの設定、`java/robustive` を読んでいる所、`backend/Dockerfile`）。始める前に、今のコードで確かめ直す
- 進め方: 試作の `CLAUDE.md` に従う（仕様が先、実装は後。SPEC に無い判断は、ユーザーに確かめる）。**6 節の「決める点」を、ユーザーに確かめてから、SPEC に書き、実装に入る**
- 正: 型と動きは、robustive-java の `docs/specifications/robustive-flow.md`。使い方の手本は、`examples/consumer/`。この文書と食い違ったら、そちらが正
- robustive-java の側は、直さない。足りないもの、使いにくい所があれば、7 節のとおりに知らせる

## 1. 頼むこと

試作の `java/robustive`（実行の仕組み）を、独り立ちしたライブラリ robustive-java に置き換える。ライブラリは、まだ Maven Central に出ていないので、**手元のソースから読む**（Gradle の composite build）。

ライブラリは、試作の `java/robustive` を元にしているが、**流れと型の名前を、Robustive-ts（1.3.0）に揃えて、作り替えてある**。パッケージの名前を変えるだけでは、コンパイルできない。4 節と 5 節を読むこと。

## 2. 依存の入れ方（手元のソースから読む）

### 2.1 設定

`java/settings.gradle.kts` に足す。

```kotlin
// robustive-java を、手元のソースから組み立てて読む（composite build）。Maven Central に出たら、この塊を消す。
// 置き場は、既定で、このリポジトリの隣。変えるときは、-ProbustiveJavaDir=<道> か、~/.gradle/gradle.properties で渡す
val robustiveJava = file(providers.gradleProperty("robustiveJavaDir").getOrElse("../../robustive-java"))
if (robustiveJava.isDirectory) {
  includeBuild(robustiveJava)
}
```

`include(...)` から `"robustive"` を外す。

各モジュールの `build.gradle.kts` の `implementation(project(":robustive"))` を、座標に変える（`domain`、`dependencies`、`application`、`backend`）。版は、`gradle/libs.versions.toml` に 1 か所で持つのがよい。

```kotlin
implementation("io.github.robustive:robustive-java:0.1.0-SNAPSHOT")
```

- `includeBuild` があると、Gradle は、この座標を、手元のソースのビルドに差し替える（jar を、どこにも置かない。robustive-java の側を直すと、次のビルドで、そのまま効く）。
- 公開したあとは、`includeBuild` の塊を消し、版を `0.1.0` にするだけで、Maven Central から読む形になる。
- 対象は Java 25、Gradle 9.9.4。試作と同じ。ライブラリの本体の依存は、JDK だけ。

### 2.2 確かめてあること、確かめていないこと

| | |
| --- | --- |
| 確かめた | 試作と同じ設定（`repositoriesMode = FAIL_ON_PROJECT_REPOS`、Java 25 の toolchain）の仮のプロジェクトで、上の形の `includeBuild` と座標から、`io.github.robustive` の型を読んで、コンパイルできた（`compileClasspath` が `project ':robustive-java'` に差し替わる） |
| 確かめていない | 試作そのものでのビルド。`backend/Dockerfile` でのビルド（下）。試作の CI |

### 2.3 Docker のビルド（決める点。6 節の 1）

`java/backend/Dockerfile` は、リポジトリの根を文脈にして、`java/` だけを写す。隣のリポジトリは、文脈の外なので、**今の Dockerfile のままでは、絵を作れない**。案:

- **A**: `docker build --build-context robustive-java=../robustive-java …` で、文脈を 1 つ足し、Dockerfile で `COPY --from=robustive-java . /workspace/robustive-java/` して、`-ProbustiveJavaDir=/workspace/robustive-java` で組み立てる。
- **B**: Maven Central に出るまで、絵は作らない（手元の `yarn java:dev` と試験だけ）。

どちらも、こちらでは試していない。

### 2.4 どのビルドを読んだかの手がかり

今のライブラリの jar には、コミットやビルドの時刻が入っていない（公開の前に入れる予定）。**版の文字（`0.1.0-SNAPSHOT`）は、ビルドを見分けない。** 読んでいるソースを確かめるときは、robustive-java の側で `git log --oneline -1` を見る。この文書の中身は、D-20（名前から引く口と `DelegateProvider` を消した）の時点のコードに合わせてある。

## 3. ライブラリの使い方

### 3.1 流れ

```java
// 1. 配線のときに、R を 1 つ作る（生成物。Robustive を継ぐ）
var R = new R();

// 2a. コードから: シーンを選ぶと、Usecase が返る。点ごとに、補完が効く
InteractResult<ListConversations, ResponseDirective> result =
    R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(accountId)
        .set(behavior)                 // 委譲（振る舞い）を渡す
        .interactedBy(actor);          // 流す（同期）

// 2b. HTTP の層から: 文字の名前と、生の値から
Optional<Usecase<?, ?>> usecase =
    R.usecaseFrom(domain, usecaseName, course, sceneName, RawValues.of(body),
        new R.Delegates(new R.Delegates.Messaging(() -> new ListConversationsBehavior(db, session))));
if (usecase.isEmpty()) return notFound();          // ドメインかユースケースの名前が、登録に無い
InteractResult<?, ?> result = usecase.get().interactedBy(actor);

// 3. 結果を見る
switch (result) {
  case InteractResult.Success<?, ?> success -> … success.lastSceneContext() …
  case InteractResult.Failure<?, ?> failure -> … failure.reason() …      // FailureReason（sealed）
}
```

- `R.…シーン(値)` や `R.usecaseFrom(…)` を呼ぶたびに、新しい `Usecase`（新しい id、新しい `Scenario`）ができる。決まった id で流すときは `usecase.withId(id)`。
- `interactedBy` は、同期。仮想スレッドで流すときは `interactedByAsync(actor)`（`CompletableFuture`）。
- 流す順: 権限（`authorize`）→ 最初の 1 歩（シーンから始めたなら、そのシーン。`usecaseFrom` なら、委譲の `entry`）→ ゴールか、指示のあるコンテキストまで `next` → `complete(result)` を、成功でも失敗でも、ちょうど 1 回。
- 権限が無いとき、シーンが無いとき、`NotImplementedYet` のときなどは、投げずに、`InteractResult.Failure` で返る。詳しい表は、仕様の文書の 2.4 節。

### 3.2 型

| 型 | 役 |
| --- | --- |
| `Robustive` | `R` の親。`register(domain, usecase, scenarioFactory)`（生成物が呼ぶ）、`usecaseFrom(…)`、`domains()`、`usecasesOf(domain)` |
| `Robustive.UsecaseFactory<S, D>` | `register` の返り値。1 つのユースケースの `Usecase` を作る（シーンから `startingWith(scene)`、生の値から `usecaseFrom(course, sceneName, raw)`。どちらも型が残る）。生成物のコースの型が使う |
| `Usecase<S, D>` | 流せる実体。`set(delegate)`、`interactedBy(actor)`、`interactedByAsync(actor)`、`withId(id)`、`id()`、`domain()`、`name()`、`course()`、`scene()`、`startsFromEntry()` |
| `Scenario<S, D>` | 振る舞いを持つ側。素のものは、委譲に回す。継いで、`next`、`entry`、`authorize`、`complete` を書いてもよい |
| `ScenarioDelegate<S, D>` | 委譲（振る舞い）。`next(to, actor, scenario)`、`entry(course, sceneName, raw, actor, scenario)`（既定は、どの名前も `SceneNotFound`）、`authorize(actor, domain, usecase)`（既定は `true`）、`complete(result)` |
| `ScenarioFactory<S, D>` | `Scenario` の作り方（`(domain, usecase, id) -> Scenario`）。素のものでよければ `Scenario::new` |
| `InteractResult<S, D>` | 結果（sealed。`Success`、`Failure`）。`id()`、`domain()`、`usecase()`、`actor()`、`performedScenario()`、`startAt()`、`endAt()`、`elapsed()` |
| `Context<S, D>` | シーンと、指示。`Context.just(scene)`、`Context.withDirective(scene, directive)` |
| `Actor` | `isAuthorizedTo(String domain, String usecase)`（既定は `true`） |
| `FailureReason` | 失敗の種類（sealed）。`NotAuthorized`、`NoSuchScene`、`NotRunHere`、`NotImplementedYet`、`BehaviorThrew`、`StepLimitExceeded` |
| `Scene`、`Course`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`@Omittable`、`@Discriminator` | 試作と同じ |
| `NotImplementedYet` | 骨組みの「まだ書いていない」の印（試作の `NotWritten`）。`getMessage()` は `NotImplementedYet: <場所>` |

シグネチャは、仕様の文書の 2 節。

### 3.3 生成物の形（`R`、コースの型、`Delegates`、振る舞いの枠）

ライブラリには、TypeScript の Proxy に当たる仕組みが無い。`R.ドメイン.ユースケース.コース.シーン(値)` は、生成物が、型とメソッドで持つ。手本は、robustive-java の `examples/consumer/src/main/java/example/`（手で書いた、形の案）。

| 作るもの | 手本 |
| --- | --- |
| `R`（`Robustive` を継ぐ。ドメインごとの中の型が、コンストラクタで `register` する）と、`Requirements`、`Delegates` | `R.java` |
| ユースケースごとのコースの型（シーンの名前のメソッドが、`Usecase<S, D>` を返す） | `messaging/ListConversationsCourses.java` |
| 振る舞いの枠（`ScenarioDelegate` を実装する abstract。`next` と `entry` を、`switch` で振り分ける） | `messaging/ListConversationsBehaviorBase.java` |
| 手で書く振る舞い、骨組み | `messaging/ListConversationsBehavior.java`、`ListConversationsSkeleton.java` |
| シーンの型（sealed interface と record） | `messaging/ListConversations.java` |

振る舞いの持たせ方は、3 通りある（`Main.java` に、全部の流し方がある）。

1. `usecase.set(delegate)`（コードから流すとき）
2. `R.usecaseFrom(…, new R.Delegates(…))`（生成物の `R` が持つ、型の付いた口。`Optional<Usecase<?, ResponseDirective>>` が返る。HTTP の層。要求のたびに、委譲を作る。**試作の Usecase API に合うのは、これ**）
3. `new R(requirements)` で、振る舞いを持つ `Scenario` の作り方を、配線のときに登録する

## 4. 試作の型からの対応

| 試作（`robustive.*`） | robustive-java（`io.github.robustive.*`） |
| --- | --- |
| `Choreography<S, D>`（`usecase()`、`next(scene)`、`entry(course, sceneName, raw)`） | `ScenarioDelegate<S, D>`（`next(Context to, Actor actor, Scenario scenario)`、`entry(course, sceneName, raw, actor, scenario)`）。`usecase()` は無い。名前は `scenario.domain()`、`scenario.usecase()` |
| `Scenario`（流す芯。`new Scenario()`、`run(choreography, start, actor, completion)`） | 無い。`Usecase#interactedBy(actor)` |
| `Start.fromEntry(course, scene, raw)` | 生成物の `R` の `usecaseFrom(domain, usecase, course, scene, raw, delegates)`（`delegates` は `R.Delegates`）。ユースケースが決まっている所（試験など）は、`factory.usecaseFrom(course, scene, raw).set(behavior)` |
| `Start`（シーンから） | `R.…シーン(値)` |
| `Usecase`（名前の組の record。`entryPathOf` など） | 無い。`Usecase<S, D>` は、流せる実体。場所の文字は `Usecase.pathOf(domain, usecase, scene)`、`Usecase.entryPathOf(domain, usecase, course, sceneName)` |
| `Result`（`Success`、`Failure`） | `InteractResult`（`Success`、`Failure`） |
| `Completion` | 無い。`ScenarioDelegate#complete(result)`（`Scenario#complete`） |
| `Actor#isAuthorizedTo(Usecase)` | `Actor#isAuthorizedTo(String domain, String usecase)` |
| `NotWritten`、`FailureReason.NotWrittenYet` | `NotImplementedYet`、`FailureReason.NotImplementedYet` |
| （無い） | `Robustive`、`Robustive.UsecaseFactory`、`Scenario<S, D>`（振る舞いを持つ側）、`ScenarioFactory` |
| `Context`、`Scene`、`Course`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`@Omittable`、`@Discriminator`、`FailureReason`（ほかの顔ぶれ） | 同じ（パッケージだけ変わる） |

## 5. 試作で直す所（`f201670` で `robustive.*` を読んでいた所）

件数は、`import robustive.` のあるファイルの数。

| 所 | 件数 | すること |
| --- | --- | --- |
| `java/robustive/`（本体 1、試験 9） | 10 | モジュールごと消す。試験は、robustive-java の側にある |
| 生成の道具（`tools/scene-contract/`）と、生成物（`domain/src/generated` 17、`application/src/generated` 16） | 33 | 道具を直して、作り直す。シーンの型から、名前の組の定数（`USECASE`）を外す。振る舞いの枠を `ScenarioDelegate` の形に。`R`、コースの型、`Delegates` を、新しく作る。`BehaviorRegistry` の役は、`Delegates` に移るはず（要る残りを、見定める） |
| 手で書いた振る舞い（`application/src/main` 15）と、その試験（16） | 31 | シーンごとのメソッドが、アクターを引数で受ける形になる（枠の形に従う） |
| `backend/src/main`（`BackendWiring`、`UsecaseApiEndpoint`、`UsecaseRequestGuard`、`CompletionLog`、`FrontendOnlyChoreography`、`SceneJson`）と、試験（5） | 11 | 下 |
| `domain/src/main`（`Actor`）、`dependencies` の試験（4）、ほか | — | `Actor#isAuthorizedTo` のシグネチャ。パッケージの名前 |
| `yarn contract:unwritten`（骨組みの数え） | — | `NotWritten` → `NotImplementedYet` |
| 層の守りの試験（各モジュールの `LayerRulesTest`） | — | パッケージの名前 `robustive` → `io.github.robustive` |

`UsecaseApiEndpoint` の、流す所の、前と後:

```java
// 前（試作）
Choreography<?, ResponseDirective> choreography = …;       // 要求のたびに作る
scenario.run(choreography, Start.fromEntry(course, scene, raw), actor, completion);

// 後
Optional<Usecase<?, ResponseDirective>> usecase =
    R.usecaseFrom(domain, usecaseName, course, scene, raw, delegates);   // delegates は R.Delegates
if (usecase.isEmpty()) { … }
InteractResult<?, ResponseDirective> result = usecase.get().interactedBy(actor);
```

気をつける所:

- **完了のログ（`CompletionLog`）**: `Completion` を渡す口は、無い。委譲の `complete(result)` で受ける。全部のユースケースに同じログを付けるなら、`interactedBy` の戻りの結果（`complete` が受けるものと同じ）を、呼んだ所で扱うか、`Supplier` を 1 つずつ `ScenarioDelegateWrapper` で包む（`DelegateProvider` は、消した。1 か所で、全部の委譲を包む口は、無い）。
- **フロントの中だけのユースケース（`FrontendOnlyChoreography`）**: `R` に登録していない名前は、`usecaseFrom` が空を返す。今は、「権限を確かめてから（だれでもない人は 401）、無いシーン（404）」の順。**同じ答えの順を保つには、登録するか、HTTP の層で先に権限を確かめるかを、決める要がある**（6 節の 2）。
- **型**: `R` の `usecaseFrom` が返すのは `Usecase<?, ResponseDirective>`。結果も `InteractResult<?, ResponseDirective>`（シーンの型だけが `?`。指示の型は、残る）。
- **流す芯の設定**: 上限と時計は、`R` のコンストラクタ（`Robustive(int stepLimit, InstantSource clock)`）で渡す。
- **試作から動きを変えた所**: 仕様の文書の 5 節の表と、2.4 節（失敗の表）を、今の試作の試験と突き合わせる。答えが変わる所があれば、7 節のとおりに知らせる。

## 6. 決める点（試作のユーザーに確かめる）

1. **Docker のビルド**（2.3 節）: 文脈を足して作るか、公開まで作らないか。
2. **フロントの中だけのユースケースの扱い**（5 節）: 答えの順（401 → 404）を、どう保つか。
3. **生成の道具を、どこまで直すか**: `R`、コースの型、`Delegates` を、試作の `tools/scene-contract` で作るか、まず手で書いて、道具は robustive-harness-ts の `scaffold` を待つか。
4. **切り替えの刻み方**: 1 回で全部か、モジュールごとか（型の名前がぶつかるので、古い `java/robustive` と並べて読むのは、難しい）。

## 7. robustive-java に知らせてほしいこと

ライブラリは、まだ公開していないので、形を直せる。次は、試作の側で回避せずに、ユーザーを通して知らせてほしい。

- 試作の試験が守っている動きで、ライブラリでは答えが変わるもの
- 生成物の形（`R`、`Delegates`、振る舞いの枠）で、作りにくい、書きにくい所
- 足りない口（試作の `java/robustive` にあって、こちらに無いもの）
- composite build で読めない、遅い、IDE が補完しない、など、依存の入れ方の困りごと
