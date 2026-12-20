# robustive-java の変更点のまとめ（robustive-harness-ts、robustive-java-poc 向け）

最終更新: 2026-12-21（頭に、置き換わったことを書いた。本文は、権限まわりの版の形のまま）

> **この文書は、送らないまま、置き換わった。** 試作向けは [to-robustive-java-poc-restructure.md](./to-robustive-java-poc-restructure.md)、雛形向けは [to-robustive-harness-ts-restructure.md](./to-robustive-harness-ts-restructure.md) が、今の形。下の本文は、組み直しの前（ブランチ `feature/authorization`）の形。

- 宛先: robustive-harness-ts（雛形を作る側）、robustive-java-poc（試作。使う側）
- 正: `docs/SPEC.md` の D-21〜D-28、5 節の未決 12、13。食い違ったら、SPEC が正。
- これは知らせ。作業の指示ではない。robustive-java のリポジトリは、読むだけにしてほしい。

## 1. 要点

1. **決まって、未公開の版に入ったもの**（2 節）: 権限まわりを Robustive-ts 1.5.0 に合わせた。`Authorizer`、`Actor#kind`、`validateEntry`、`unauthorized`。
2. **検討中のもの**（4 節。**まだ決まっていない。合わせる作業を始めないでほしい**）: `interactedBy` の包む引数（`recursiveWrapper`）、シーンの record をコースの中に入れ子にする形。
3. **`main` は、前の形のまま。** 今の雛形の見本と、今の試作は、そのまま動く。

## 2. 決まって、未公開の版に入ったもの

### 2.1 場所

| | 場所 | 状態 |
| --- | --- | --- |
| 前の形 | ブランチ `main`、作業ツリー `/Users/yusuke/Workspaces/jibunstyle/robustive-java` | コードは、D-20 までの形 |
| 未公開の版 | ブランチ `feature/authorization`、作業ツリー `/Users/yusuke/Workspaces/jibunstyle/robustive-java-authorization` | push していない |

- 手本: 未公開の版の `examples/consumer/src/main/java/example/`（`R.java`、`SampleAuthorizer.java`、`SampleActorKind.java`、`SampleActor.java`、`messaging/`）。
- 型と流れ: 未公開の版の `docs/specifications/robustive-flow.md`。
- こちらの検査: 根 148 件、見本 19 件（失敗 0、飛ばし 0）。
- composite build で読むときは、読む先を、未公開の版の作業ツリーに向ける。

### 2.2 公開の型の差（`main` → 未公開の版）

```java
// 足した（D-22）
@FunctionalInterface
public interface Authorizer { boolean canAuthorize(Actor actor, String course, String sceneName); }

// 変えた（D-23、D-28）: isAuthorizedTo を消し、kind を足した
public interface Actor { Enum<?> kind(); }

// Robustive（D-22）: 3 引数の register は、消した。4 引数だけ
protected final <S extends Scene, D> UsecaseFactory<S, D> register(
    String domain, String usecase, ScenarioFactory<S, D> scenarioFactory, Authorizer authorizer);

// ScenarioDelegate<S, D>
Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario);                      // 変えていない
default Context<S, D> validateEntry(                                                             // entry から名前を変え、引数の順を変えた（D-26、D-27）
    Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario) throws Exception;
default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName);   // 3 引数 → 5 引数（D-25）
default Context<S, D> unauthorized(                                                              // 足した（D-25）
    Actor actor, String course, String sceneName, Scenario<S, D> scenario) throws Exception;
default void complete(InteractResult<S, D> result);                                              // 変えていない

// InteractResult.Success: 最後の部品に boolean unauthorized を足した（D-25）
```

`ScenarioDelegateWrapper` と `Scenario` も、同じ形に合わせてある。

| 前（`main`） | 未公開の版 |
| --- | --- |
| `entry(course, sceneName, raw, actor, scenario)` | `validateEntry(actor, course, sceneName, raw, scenario)` |
| `authorize(actor, domain, usecase)` | `authorize(actor, domain, usecase, course, sceneName)` |
| `Actor#isAuthorizedTo(…)` | 無い。`Actor#kind()` |
| `register(domain, usecase, scenarioFactory)` | `register(domain, usecase, scenarioFactory, authorizer)` |
| 権限が無いと、いつも `Failure(NotAuthorized)` | `unauthorized` がゴールを返せば、成功（印つき） |

### 2.3 流れ（外から来た名前で始めたとき）

1. `validateEntry(actor, course, sceneName, raw)` を呼ぶ。**だれに対しても、権限の確かめより先に。** 投げた、知らない名前（`SceneNotFound`）、`null` → 権限を確かめずに、その失敗で終える。
2. 終わりのシーン（ゴールか、指示つき）が返った → 権限を確かめずに、そのシーンで終える。並びは `[そのシーン]`、`unauthorized() == false`。
3. 終わりでないシーン X が返った → `authorizer.canAuthorize(actor, course, sceneName)` と、委譲の `authorize(…)` の AND（表が断れば、委譲は呼ばない）。渡す名前は、外から来たコースとシーンの名前。
4. 権限が無い → `unauthorized(actor, course, sceneName, scenario)`。goals のシーンが返れば、成功で、並びは `[X, ゴール]`、`unauthorized() == true`。`null` か、goals でないシーンなら、`Failure(NotAuthorized)` で、並びは `[X]`。
5. 権限がある → X から、`next` で進む。
6. どの場合も、`complete` を、ちょうど 1 回呼ぶ。

シーンから始めたとき（`R.….コース.シーン(値)`）は、1 と 2 が無く、3 から。始めのシーンがゴールでも、権限を確かめる。

### 2.4 行き先を書く所は、2 つ

| 場面 | 書く所 | 結果の印 |
| --- | --- | --- |
| 始めのシーンを作れない（サインインしていない、値が正しくない） | 入口（`validateEntry` から呼ばれる、手で書くメソッド） | 付かない |
| 始めのシーンは作れたが、表が許していない | `unauthorized` | 付く |

- 入口のシーンは、アクターから決まる値（名義の id など）を持ってよい。入口が、アクターから足す。
- 入口が返すゴールは、表を通らない。アクターと値の理由のものだけにし、データを引いて返さない。副作用を書かない。
- 表と入口の食い違い（表が許す種別を、入口が扱っていない）は、ライブラリも道具も見つけられない。プロダクトの試験で見る。

### 2.5 Robustive-ts 1.5.0 と、変えている所

| | Robustive-ts 1.5.0 | Java |
| --- | --- | --- |
| 種別の型 | `kind: string` | `Enum<?> kind()`（プロダクトは、戻りの型を狭めて書ける） |
| 表の置き場 | `Scenario` の `static authorizations`。ライブラリが引く | 生成物が持ち、確かめる関数（`Authorizer`）を `register` に渡す。ライブラリは、表の形を知らない |
| 権限が無く、行き先も無い | 投げる。`complete` を呼ばない | `Failure(NotAuthorized)` を返す。`complete` を呼ぶ |
| 外から来た値で始める | 値をそのまま入れて、シーンを作る | `validateEntry` が、値を確かめて、シーンを作る。終わりのシーンを返したら、権限を確かめずに終える |

### 2.6 シーンの印の名前: `Scene` → `Scenes`（D-29）

```java
// 前
public sealed interface ListConversations extends Scene {
  sealed interface Basics extends ListConversations, Scene.Basic {}
// 変更
public sealed interface ListConversations extends Scenes {
  sealed interface Basics extends ListConversations, Scenes.Basic {}
```

- 変わるのは、名前だけ: `Scenes`、`Scenes.Basic`、`Scenes.Alternative`、`Scenes.Goal`、`Scenes.nameOf(…)`、`Scenes.courseOf(…)`、型引数の `S extends Scenes`。
- 変わらない: 1 つのシーンを指す名前（`Context#scene()`、`SceneNotFound`、`FailureReason.NoSuchScene`、引数の `sceneName`）。
- わけ: ユースケースの型は、「シーンの、どれか」（TS の Union Type）。Robustive-ts の型 `Scenes` と、名前を揃える。
- 効く所: 雛形の生成物と、試作の、`Scene` を書いている所の全部（`import`、`extends Scene`、`Scene.Basic` など、`Scene.nameOf`）。

## 3. それぞれに効く所

### 3.1 robustive-harness-ts（雛形）

- `ActorKind`（enum）を、定義の `static authorizations` の鍵から作る。
- `Authorizer` を作り、`R` の `register` の 4 つめの引数に渡す。こちらの見本は、`actor.kind() instanceof SampleActorKind kind` のあと `switch` で答え、知らない enum と null を断る（生成物がどう扱うかは、そちらの決め）。
- 枠の、入口の振り分け: `entry` → `validateEntry`、引数の順（アクターが先頭）。手で書くメソッドの形（`入口_<シーン>(raw, actor)`）は、そのまま。
- `unauthorized` を、枠か、手で書く所に置く（既定は `null`。`throws Exception` が付くので、まだ書いていない行き先は、印 `NotImplementedYet` で分かる）。
- `authorize` を上書きしている所があれば、5 引数に。`Actor#isAuthorizedTo` を使っている所があれば、消す。
- 規約（`rules/java.md`）に、2.4 節の 3 点。
- `FrontendOnlyDelegate`: `validateEntry` を書かなければ、権限の無いアクターにも `NoSuchScene`（入口が先のため）。

### 3.2 robustive-java-poc（試作）

- 雛形が合わせた生成物に、入れ替える。
- アクターの型に、`kind()` を足す（種別の enum は、生成物）。`isAuthorizedTo` は、消す。
- 入口のシーンが名義を持つ 7 つ: 今の書き方（アクターを見て、名義を足す）のまま、書ける見込み。定義は、直さない。
- 入口でアクターの種別を見て、ゴールを返している所: そのままでも動く（そのゴールには、印が付かない）。表が断ったときの行き先を、`unauthorized` に書くかは、プロダクトの選び。
- `UsecaseApiEndpoint`: 流す所は、変えずに済む見込み。`unauthorized` がゴールを返したときは、ふつうの成功と同じ道で、ゴールの指示が応答になる。
- 変わる見込みの動き: 権限の無い相手 × 入口でないシーン → 401 ではなく、`NoSuchScene`（404）。
- **こちらでは、試作を流していない。** 上は、コードを読んだ見立て。

## 4. 検討中のもの（まだ決まっていない）

### 4.1 `interactedBy` の包む引数（SPEC の未決 12）

- Robustive-ts には `interactedBy(actor, recursiveWrapper?)` があり、Java には無い（食い違い）。
- 使い道: 流れをまたぐ文脈で、トランザクションを持つ（シーン 1 で始め、シーン 3 で確定。包む側が、開いたままなら巻き戻す）。Robustive-ts では `AsyncLocalStorage`、Java では `ScopedValue`（Java 25）が当たる。
- 案（決定ではない）:

  ```java
  usecase.interactedBy(actor, recursive -> transaction.runWithAutoClose(where, recursive));
  // recursive は Supplier<InteractResult<S, D>>。包む口は、InteractResult<S, D> を返す
  ```

- 決めていないこと: 引数の型と名前、`interactedByAsync` にも付けるか、`validateEntry` を包みの中に入れるか。Robustive-ts は、権限の確かめと `unauthorized` を、包みの外に置き、`complete` を、包みの中で呼ぶ。
- 試作に効く見込み: `UsecaseApiEndpoint` の、外から包んでいる所（`scope.runWithAutoClose(() -> usecase.interactedBy(actor) …)`）が、包む引数に移る。完了のログを取る位置が、変わりうる。

### 4.2 シーンの record を、コースの中に入れ子にする（SPEC の未決 13）

```java
// 今
new ListConversations.システムは参加している会話の一覧を取得する(accountId)
// 案
new ListConversations.Basics.システムは参加している会話の一覧を取得する(accountId)
```

```java
public sealed interface ListConversations extends Scene {
  sealed interface Basics extends ListConversations, Scene.Basic {
    record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}
  }
  sealed interface Goals extends ListConversations, Scene.Goal {
    record システムは会話の一覧を表示する(List<ConversationSummary> conversations) implements Goals {}
  }
}
```

- 狙い: 直に作るときも、どのコースのシーンかが、コードで読める（`R.….basics.シーン(値)` と、並びが揃う）。コースが違えば、同じ名前のシーンを置ける。
- Java で書けることは、小さなコードで確かめた（コンパイル、実行、`switch` の漏れの検査）。ライブラリの本体は、変えずに済む見込み（見本を直して流しては、いない）。
- 効く所: 雛形が作るシーンの型。試作の、`new …シーン(` と `case …シーン` の全部。
- 生成物の形なので、robustive-harness-ts と一緒に決める。急がない。

## 5. このあとの順（見込み）

1. 4 節の 2 件を、決める（こちらのユーザー）。決まったら、未公開の版に入れて、知らせる。
2. robustive-harness-ts が、Java の層を、1 回で合わせる。
3. robustive-java-poc が、未公開の版と、新しい雛形の 2 つで確かめる。
4. 通ったら、robustive-java が、`main` に入れる。

## 6. 確かめていないこと

- 雛形が作る本物の生成物を、未公開の版と組み合わせて、コンパイルして流すこと。
- 試作を、未公開の版で流すこと。
- Robustive-ts 1.5.0 は、まだ npm に出ていない（ブランチの実装を読んだ）。
- 4 節のコードは、案。ライブラリには、入っていない。
