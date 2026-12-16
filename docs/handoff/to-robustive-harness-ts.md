# 返事: Robustive の Java の実行の仕組み（robustive-harness-ts 向け）

最終更新: 2026-12-16（生成するものに `Delegates` を足した（D-14）。公開の前の下書き）

- 宛先: robustive-harness-ts（`scaffold` の Java の雛形と、`check` を作るセッション）
- 出どころ: robustive-java（`git@github.com:Robustive/robustive-java.git`。まだ push していない。ユーザーの手元では `robustive-java/`）
- もとの頼み: [from-robustive-harness-ts-runtime.md](./from-robustive-harness-ts-runtime.md) の 5 節
- 正: このリポジトリの `docs/SPEC.md`。型と動きの詳しい説明は [../specifications/robustive-flow.md](../specifications/robustive-flow.md)。ここは、その写しと、頼みごと

## 1. 先に知らせること: 指示書の前提から、変わった

指示書は「中身は、試作の `java/robustive` を、そのまま移す」だった。そのあと、ユーザーと決めて、**流れと、型の名前を、Robustive-ts 1.2.0 に揃えた**（SPEC の D-12）。生成の道具を直すことも、あり、とユーザーは言っている。**雛形の形が、試作の生成物から変わる。** 2 節と 5 節を読んで、生成の道具の直しを、見積もってほしい。

```java
// 流し方（Robustive-ts の R.…scene(値).interactedBy(actor) と同じ）
var R = new R(requirements);
InteractResult<ListConversations, ResponseDirective> result =
    R.messaging.listConversations.basics.システムは参加している会話の一覧を取得する(accountId).interactedBy(actor);
```

## 2. 状態

| もの | 状態 |
| --- | --- |
| 本体と試験 | 手元で動く（根 91 件、利用側の見本 9 件。人の目は、まだ通っていない） |
| 公開（Maven Central） | **まだ**。座標と版は決まった。公開の設定は、これから |
| 公開の型のシグネチャ | 仕様の文書の 2 節。初めの公開（`0.1.0`）までは、変わることがある。変えたら、この文書を同じ時に直す |

## 3. 依存の書き方（SPEC の D-4、D-6、D-7、D-10）

```kotlin
implementation("io.github.robustive:robustive-java:0.1.0")
```

- Maven Central から配る。版は、セマンティック バージョニング（0.x のあいだは、壊す変更で 2 桁目を上げる）。
- 対象は Java 25 以上。本体の依存は、JDK だけ。
- **公開の前に試すとき**: このリポジトリを手元に置き、利用側の `settings.gradle.kts` に `includeBuild("<このリポジトリへの道>")` を書き、依存を `io.github.robustive:robustive-java:0.1.0-SNAPSHOT` にする。手本は `examples/consumer/`。
- パッケージは **`io.github.robustive`**（試作の `robustive` から変えた）。設定の既定を、この名前にしてほしい。

## 4. 試作からの、型の対応

| 試作（`robustive.*`） | ここ（`io.github.robustive.*`） |
| --- | --- |
| `Choreography<S, D>` | `ScenarioDelegate<S, D>`（`next` の引数が変わった。下） |
| `Scenario`（流す芯。`run`） | 無い。`Usecase#interactedBy(actor)` |
| `Usecase`（名前の組の record） | 無い。`Usecase<S, D>` は、流せる実体。名前は `domain()`、`name()` |
| `Result`（`Success`、`Failure`） | `InteractResult`（`Success`、`Failure`） |
| `Completion` | 無い。`ScenarioDelegate#complete(result)` |
| `Start` | 無い。`R.…シーン(値)` か、`R.usecaseFrom(domain, usecase, course, sceneName, raw)`（`Optional<Usecase<?, ?>>`。名前が無ければ、空） |
| `Actor#isAuthorizedTo(Usecase)` | `Actor#isAuthorizedTo(String domain, String usecase)`（既定は `true`） |
| `NotWritten` | `NotImplementedYet` |
| `FailureReason.NotWrittenYet` | `FailureReason.NotImplementedYet` |
| （無い） | `Robustive`、`Scenario<S, D>`（振る舞いを持つ側）、`ScenarioFactory<S, D>`、`DelegateProvider`、`Robustive.UsecaseFactory<S, D>`（`register` の返り値。コースの型が受ける） |
| `Scene`、`Course`、`Context`、`RawValues`、`RawValue`、`SceneNotFound`、`ShouldNotRunHere`、`@Omittable`、`@Discriminator`、`FailureReason`（ほかの顔ぶれ） | 同じ |

シグネチャは、仕様の文書の 2 節。

## 5. 雛形（生成物）の形

手本は、`examples/consumer/src/main/java/example/`（手で書いたもの。生成物の形の案）。仕様の文書の 3 節に、決まりがある。

| 生成するもの | 手本 | 試作の生成物との違い |
| --- | --- | --- |
| シーンの型（sealed interface と record） | `messaging/ListConversations.java` | 定数 `USECASE` を、持たない。ほかは同じ |
| `R`（`Robustive` を継ぐ）と `Requirements` | `R.java` | **新しい**。全部のドメインとユースケースを、公開のフィールドで持つ |
| `Delegates`（`R` の中。`DelegateProvider` を実装する record） | `R.java` | **新しい**。ユースケースごとに、`Supplier<ScenarioDelegate<S, D>>` のフィールド。`delegateFor` は、名前への `switch`。`R.usecaseFrom(…, delegates)` に渡す（仕様の文書の 2.9 節、3 節） |
| ユースケースごとのコースの型 | `messaging/ListConversationsCourses.java` | **新しい**。コースの中に、シーンの名前のメソッド（引数は、record の部品。返り値は `Usecase<S, D>`） |
| 振る舞いの枠（abstract） | `messaging/ListConversationsBehaviorBase.java` | `ScenarioDelegate` を実装する。`next(Context to, Actor actor, Scenario scenario)` を、シーンの型への `switch` で振り分け、**アクターを、シーンごとのメソッドに渡す**（コンストラクタでは、持たない）。`authorize` は `actor.isAuthorizedTo(domain, usecase)` |
| 手で書く骨組み | `messaging/ListConversationsSkeleton.java` | 中身は `throw new NotImplementedYet("<場所>")`（6 節） |
| （任意）振る舞いを持つ `Scenario` | `messaging/ListConversationsScenario.java` | **新しい**。`Requirements` に登録する形（HTTP の層から流すユースケースは、こちら。仕様の文書の 3 節） |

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
- 流すと、`FailureReason.NotImplementedYet` になる（投げずに、`InteractResult.Failure` で返る）。

## 7. 版が合わないとき

雛形の形と、ライブラリの版が合わないと、**利用側のコンパイルの誤り**になる（無い型、無いメソッド、sealed の `switch` の漏れ）。実行時に分かる仕組みは、置いていない。

## 8. そちらで決めてほしいこと、知らせてほしいこと

1. **5 節の形で、生成できるか。** 作りにくい所（`Requirements` と `Delegates` の record、コースの型、枠がアクターを `Actor` の型で受けること）があれば、決める前に、知らせてほしい。こちらは、まだ公開していないので、合わせて直せる。
2. **場所の文字の形が、指示書と、ライブラリで違う。**
   - 指示書の案: `<ドメイン>.<ユースケース>/<シーン>`
   - ライブラリの `Usecase.pathOf` ／ `entryPathOf` が作る形: `<ドメイン>.<ユースケース>.<コース>.<シーン>`、入口は `<ドメイン>.<ユースケース>.endpoints.<コース>.<シーン>`
   - 骨組みは、シーン 1 つにつき、振る舞いと入口の 2 か所で投げる。指示書の形だと、その 2 つが、同じ文字になる。
   - ライブラリは、どちらでも受ける。雛形で、どちらにするかを、決めて、知らせてほしい。
3. `scaffold` が作る本物の雛形ができたら、このリポジトリの見本（`examples/consumer/` と、`src/test/java/io/github/robustive/sample/`）を、差し替えたい。
4. 入口の仕組みを、Robustive-ts にも入れる頼みを、別に出す（[to-robustive-ts-entry.md](./to-robustive-ts-entry.md)）。入口の定義の書き方が、そちらで変わると、TypeScript の雛形にも響く。
