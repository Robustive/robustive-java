# 返事: Robustive の Java の実行の仕組み（robustive-harness-ts 向け）

最終更新: 2026-12-15（**古い。** 流れと名前を Robustive-ts に揃える、と決まった（SPEC の D-12）。4 節と 5 節は、書き直す前の形。今の形は `docs/specifications/robustive-flow.md`）

- 宛先: robustive-harness-ts（`scaffold` の Java の雛形と、`check` を作るセッション）
- 出どころ: robustive-java（`git@github.com:Robustive/robustive-java.git`。まだ push していない）
- もとの頼み: [from-robustive-harness-ts-runtime.md](./from-robustive-harness-ts-runtime.md) の 5 節
- 正: このリポジトリの `docs/SPEC.md`。ここは、その写し。食い違ったら SPEC が正

## 1. 状態

| もの | 状態 |
| --- | --- |
| 本体と試験 | 手元で動く（根 56 件、利用側の見本 4 件。人の目は、まだ通っていない） |
| 公開（Maven Central） | **まだ**。座標と版は決まった。公開の設定は、これから |
| 公開の型のシグネチャ | 下の 4 節。初めの公開（`0.1.0`）までは、変わることがある。変えたら、この文書を同じ時に直す |

## 2. 依存の書き方（SPEC の D-4、D-6、D-10）

```kotlin
implementation("io.github.robustive:robustive-java:0.1.0")
```

- グループ `io.github.robustive`、アーティファクト `robustive-java`。Maven Central から配る。
- 版は、セマンティック バージョニング。0.x のあいだは、壊す変更で 2 桁目を上げる。
- **公開の前に試すとき**: このリポジトリを手元に置き、利用側の `settings.gradle.kts` に `includeBuild("<このリポジトリへの道>")` を書き、依存を `io.github.robustive:robustive-java:0.1.0-SNAPSHOT` にする（composite build）。手本は `examples/consumer/`。
- 対象は Java 25 以上（D-7）。本体の依存は、JDK だけ。

## 3. パッケージの名前（D-6）

**`io.github.robustive`**（試作の `robustive` から変えた）。雛形の `import` は、`import io.github.robustive.Scene;` の形になる。robustive-harness-ts の設定の既定は、この名前にしてほしい。

## 4. 公開の型

試作から名前を変えたのは、2 つだけ:

| 試作 | ここ |
| --- | --- |
| `robustive.NotWritten` | `io.github.robustive.NotImplementedYet` |
| `robustive.FailureReason.NotWrittenYet` | `io.github.robustive.FailureReason.NotImplementedYet` |

足したのは、`Choreography#interactedBy`（2 つ。5 節）だけ。ほかの型の名前、シグネチャ、動きは、試作（robustive-java-poc の `f201670`）と同じ。

### 4.1 雛形（生成物）が使う所

```java
public interface Scene {
  interface Basic extends Scene {}
  interface Alternative extends Scene {}
  interface Goal extends Scene {}
  static String nameOf(Scene scene);
  static Course courseOf(Scene scene);
}

public enum Course { basics, alternatives, goals;
  static Optional<Course> fromName(String name);
}

public record Usecase(String domain, String name) {
  String pathOf(Scene scene);                             // ドメイン.ユースケース.コース.シーン
  String entryPathOf(String course, String sceneName);    // ドメイン.ユースケース.endpoints.コース.シーン
}

public record Context<S extends Scene, D>(S scene, D directive) {
  static <S extends Scene, D> Context<S, D> just(S scene);
  static <S extends Scene, D> Context<S, D> withDirective(S scene, D directive);
  boolean hasDirective();
  boolean isTerminal();
  Course course();
  String sceneName();
}

public interface Choreography<S extends Scene, D> {
  Usecase usecase();
  Context<S, D> next(S scene) throws Exception;
  Context<S, D> entry(String course, String sceneName, RawValues raw) throws Exception;
  default Result<S, D> interactedBy(Actor actor, Start<S> start);
  default Result<S, D> interactedBy(Actor actor, Start<S> start, String id, Completion completion);
}

public final class SceneNotFound extends RuntimeException    { SceneNotFound(String where);    String where(); }
public final class ShouldNotRunHere extends RuntimeException { ShouldNotRunHere(String where); String where(); }

public @interface Omittable {}
public @interface Discriminator { String value(); }
```

`RawValues`、`RawValue`（`Absent`、`Null`、`Text`、`Numeric`、`Bool`、`Array`、`Fields`）は、試作と同じ。メソッドの一覧は、ソース（`src/main/java/io/github/robustive/RawValues.java`、`RawValue.java`）を見てほしい。

### 4.2 手で書く骨組みが使う所: `NotImplementedYet`（D-2、D-8）

```java
public final class NotImplementedYet extends RuntimeException {
  public NotImplementedYet(String where);   // null は断る（NullPointerException）
  public String where();                     // 渡した文字のまま
}
// getMessage() は "NotImplementedYet: " + where
```

- 骨組みの中身は `throw new NotImplementedYet("<場所>");`。`check` は、この構文を数えればよい。
- **ライブラリは、場所の文字の形を確かめない**（受け取った文字を、そのまま持つ）。
- 流すと、`FailureReason.NotImplementedYet(NotImplementedYet error)` になる（投げずに、`Result.Failure` で返る）。

### 4.3 流す側が使う所

`Actor`（`boolean isAuthorizedTo(Usecase)`）、`Start`（`fromScene(S)`、`fromEntry(course, sceneName, raw)`）、`Result`（`Success`、`Failure`）、`FailureReason`（`NotAuthorized`、`NoSuchScene`、`NotRunHere`、`NotImplementedYet`、`BehaviorThrew`、`StepLimitExceeded`）、`Completion`（`NONE`、`complete(Result<?, ?>)`）、`Scenario`（`run(id, actor, choreography, start, completion)`）。

## 5. 流し方: `interactedBy`（D-11）

```java
Result<S, D> result = behavior.interactedBy(actor, Start.fromEntry(course, sceneName, raw));
Result<S, D> result = behavior.interactedBy(actor, Start.fromScene(scene), id, completion);
```

- Robustive-ts の `usecase.interactedBy(actor)` に当たる呼び方。中で `Scenario#run` を呼ぶ。
- 短いほうは、id を新しく作り（`UUID`）、完了の受け口は、何もしない。
- 回数の上限（既定 1,000）と時計を変えるときは、`Scenario#run` を直に使う。
- **雛形と、その説明は、`interactedBy` を先に書いてほしい。**

## 6. 版が合わないとき

雛形の形と、ライブラリの版が合わないと、**利用側のコンパイルの誤り**になる（無い型、無いメソッド、sealed の `switch` の漏れ）。実行時に分かる仕組みは、置いていない。

## 7. そちらで決めてほしいこと、知らせたいこと

1. **場所の文字の形が、指示書と試作で違う。**
   - 指示書の案: `<ドメイン>.<ユースケース>/<シーン>`
   - 試作の骨組みと、このライブラリの `Usecase#pathOf` ／ `entryPathOf` が作る形: `<ドメイン>.<ユースケース>.<コース>.<シーン>`、入口は `<ドメイン>.<ユースケース>.endpoints.<コース>.<シーン>`
   - 骨組みは、シーン 1 つにつき、振る舞いと入口の 2 か所で投げる（試作の形）。指示書の形だと、その 2 つが同じ文字になる。
   - ライブラリは、どちらでも受ける。**雛形でどちらにするかを、決めて、知らせてほしい。** TypeScript の印と文字を揃えるなら、`Usecase#pathOf` の形を変える案もある（公開の型の動きの変更なので、こちらはユーザーに確かめてから）。
2. このライブラリの試験の見本（`src/test/java/io/github/robustive/sample/`）と、利用側の見本（`examples/consumer/`）は、試作の生成物の形の写し。**`scaffold` が作る本物の雛形ができたら、差し替えたい。** 形が決まったら、知らせてほしい。
3. 公開の型の名前とシグネチャを変えるときは、決める前に、この文書で知らせる。
