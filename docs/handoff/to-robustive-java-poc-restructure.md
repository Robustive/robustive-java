# 知らせ: 公開の型を組み直した版（robustive-java-poc 向け）

最終更新: 2026-12-21（`progress` の行に D-49 を足した）

- 宛先: robustive-java-poc（試作。このライブラリを、composite build で読んでいる側）
- 出どころ: robustive-java。SPEC の D-27〜D-49（どれも、ユーザーの決定か、裁量で決めて SPEC に書いたもの）
- 版の場所: ブランチ `feature/restructure`（手元では `../robustive-java-restructure`。`216cfdc`。**push も公開もしていない**）。`main`（今、試作が読んでいる形）は、変えていない
- 正: `docs/SPEC.md`。型と流れは、そのブランチの `docs/specifications/robustive-flow.md`。形の手本は、そのブランチの `examples/consumer/src/main/java/example/`
- **今、直す必要は無い。** 雛形（robustive-harness-ts）が、この形に合わせて直ってから、雛形を作り直して、組み立てて確かめてほしい（3 節）。先に読んで、困る所があれば、教えてほしい（4 節）
- 前のまとめ（[to-robustive-harness-ts-and-java-poc-changes.md](./to-robustive-harness-ts-and-java-poc-changes.md)。権限まわりだけ）は、この文書で置き換わる

## 1. 何が変わるか（手短に）

軸が、変わった（D-30）: Robustive-ts で**できること**を、実現する。**形**は、Java で単純にできる所は、単純にする。

| 今（`main`） | 組み直しの版 |
| --- | --- |
| `R r = new R(requirements, …)`、`r.messaging.listConversations.basics.シーン(値)` | **`R` のインスタンスを作らない。** `R.Messaging.ListConversations.Basics.シーン(値)`（型の入れ子を、クラスの名前でたどる） |
| シーンの record は、ユースケースの型の直下 | **コースの interface の中**（`ListConversations.Basics.シーン`）。コースが違えば、同じ名前を置ける（D-37） |
| 印の型 `Scene` | **`Scenes`**（`Scenes.Basic`／`Alternative`／`Goal`。D-29） |
| `Requirements`、`ScenarioFactory`、`Scenario` を継いだクラス、`register` | **無い。** 振る舞いは、`usecase.set(delegate)` だけ（D-31） |
| `R.Delegates`（record）に、振る舞いを並べる | **`DelegateMap`**（鍵は `FACTORY`。D-36） |
| `r.usecaseFrom(domain, usecase, course, scene, raw, delegates)`（生成物の `switch`） | **`R.FACTORIES.usecaseFrom(domain, usecase, course, scene, raw)`**（`Optional<Usecase<?, D>>`。振る舞いは、あとで `set`。D-39） |
| `next(to, actor, scenario)` など、最後に `scenario` | **`scenario` の引数が無い。** `next(to, actor)`（D-44） |
| `validateEntry(course, sceneName, raw, scenario)` → 権限 | **`validateEntry(actor, course, sceneName, raw)`** が先 → 権限（D-27） |
| 権限は `actor.isAuthorizedTo(domain, usecase)` | **`Authorizer`（表）** + 振る舞いの `authorize`。断られたら `unauthorized(actor, course, sceneName)` が、行き先のゴールを返す（D-21〜D-25） |
| `Actor` は、印だけ | **`Enum<?> kind()`** が要る。`canAccessPage(String)` は既定 `false`（D-28、D-43） |
| 上限 1,000 と時計を、`R` を作るときに渡す | **上限は `Robustive.setStepLimit(n)`、既定 100。** 時計の差し替えは、無い（D-40） |
| フロントの中だけのユースケースも、`usecaseFrom` に載る（`FrontendOnlyDelegate`） | **載らない。** 見つからない（空）→ 入口が **404**（D-38） |

## 2. 形（見本の実物から）

### 2.1 生成物

```java
public final class R {
  private R() {}
  public interface Messaging extends ListConversationsUsecase {}
  public static final UsecaseFactoryMap<ResponseDirective> FACTORIES =
      UsecaseFactoryMap.of(Messaging.ListConversations.FACTORY);
}

public interface ListConversationsUsecase {            // 入れ物（名前は、雛形が決める）
  sealed interface ListConversations extends Scenes {
    UsecaseFactory<ListConversations, ResponseDirective> FACTORY =
        UsecaseFactory.of("messaging", "listConversations", new SampleAuthorizer());
    sealed interface Basics extends ListConversations, Scenes.Basic {
      record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}
      static Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(AccountId accountId) {
        return FACTORY.create(new システムは参加している会話の一覧を取得する(accountId));
      }
    }
    sealed interface Goals extends ListConversations, Scenes.Goal { … }
  }
}

public final class Delegates {                         // 雛形が生成する。入れ忘れが、コンパイルで止まる
  public static DelegateMap of(Supplier<ScenarioDelegate<ListConversations, ResponseDirective>> listConversations) {
    return DelegateMap.builder().put(ListConversations.FACTORY, listConversations).build();
  }
}
```

- `new` なしは、流せる `Usecase`。`new` ありは、シーンの値（振る舞いが返すのは、こちら）。

### 2.2 使う側（入口）

```java
DelegateMap delegateMap = Delegates.of(() -> new ListConversationsBehavior(deps));   // 起動のとき、1 か所
delegateMap.requireAll(R.FACTORIES);                                                  // 手で builder を使うときの、入れ忘れの確かめ

public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
  return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
}

return R.FACTORIES.usecaseFrom(domain, usecase, course, sceneName, raw)
    .map(found -> respond(trigger(found)))
    .orElseGet(() -> reject(404, "notFound"));        // 知らない名前、フロントの中だけのユースケース
```

- `DelegateMap#get` は、呼ぶたびに、作り方（`Supplier`）を 1 回呼ぶ。プロダクトの依存は、その作り方の中で渡す。
- トランザクションなど、流れの間だけの文脈は、**包む引数**で（D-41）。`ScopedValue` を、`interactedByAsync` でも読める。

  ```java
  usecase.set(delegateMap.get(usecase))
      .interactedBy(actor, recursive -> scope.runWithAutoClose(recursive));
  ```

  包むのは、シーンを進める繰り返しと、`complete`。**`validateEntry`、権限、`unauthorized` は、包みの外**（そこで終わったときの `complete` も、外）。包む口は、`recursive` を、ちょうど 1 回呼ぶ（呼ばない／2 回以上は、`IllegalStateException`。D-46）。

### 2.3 振る舞い

```java
Context<S, D> next(Context<S, D> to, Actor actor) throws Exception;
Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw) throws Exception;
boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName);
Context<S, D> unauthorized(Actor actor, String course, String sceneName) throws Exception;
void complete(InteractResult<S, D> result);
```

- 入口は、アクターを受ける。名義（`accountId`）は、入口が、アクターから足して、始めのシーンを作る。入口が、終わりのシーン（401 のゴールなど）を返したら、権限を確かめずに、そこで終わる。
- 実行の id は、振る舞いの中で `Usecase.currentId()`（流れの外で呼ぶと、例外。D-44）。
- 手で書くメソッドの形（`入口_<シーン>(RawValues raw, Actor actor)`、`<シーン>(シーンの型 scene, Actor actor)`）は、雛形の抽象クラスが決める。今も `scenario` を受けていないので、変わらない見込み（robustive-harness-ts の見立て）。

### 2.4 動きが変わる所

| 場面 | 動き |
| --- | --- |
| 流して終わった `Usecase` を、もう 1 回流す | `IllegalStateException`（D-47）。始めから流すなら、作り直すか `withId` |
| 振る舞いを 100 回より多く呼ぶ | 失敗（`StepLimitExceeded`）。要るなら、起動のとき `Robustive.setStepLimit(n)` |
| 振る舞いの `authorize` | `interactedBy`／`progress` を呼ぶたびに 1 回。表（`Authorizer`）は、まだ進んでいないときだけ（D-48） |
| 足した口 | `usecase.currentContext()`、`usecase.progress(actor)`（1 歩だけ。D-42）。ゴールで呼んだら `IllegalStateException`。指示つきで止まった所からは、`progress` で 1 歩進めて、`interactedBy` で続けられる（D-49） |

## 3. 試作に、頼みたいこと（雛形が直ってから）

1. 雛形を作り直し、組み直しの版（`../robustive-java-restructure`）を composite build で読んで、コンパイルと試験を通す。
2. 入口（`UsecaseApiEndpoint`）を、2.2 節の形に直す。見つからないときは、**404**（今は、500 になる書き方）。
3. トランザクションの `scope.runWithAutoClose(…)` を、外から包む形から、包む引数に移す（移さなくても、同期の `interactedBy` なら、今の形で動く）。
4. 手で触って確かめる回（T-1.5 に当たるもの）を、この版で。

## 4. 先に、教えてほしいこと（見立てで構わない）

1. 振る舞いを、100 回より多く呼ぶシナリオが、あるか。
2. 入口が、「定義にはあるが、バックエンドには無い」（フロントの中だけ）と、「定義に無い」を、言い分けたい場面が、あるか（どちらも 404 で、困らないか）。
3. 振る舞いの中で、`scenario`（`id()` など）を使っている所が、あるか（こちらで grep した限りでは、無かった）。
4. 同じ `Usecase` を、2 回流している所が、あるか。
5. `complete` の中で、トランザクションの文脈を、当てにしている所が、あるか（包みの外で終わったときの `complete` は、文脈の外）。

## 5. 確かめていること、いないこと

- 確かめた: 組み直しの版の、根 213 件、見本 20 件の試験（失敗 0、飛ばし 0）。
- 確かめていない: 本物の雛形と、試作で、組み立てること。エディタの補完が、`R.Messaging.…` で効くか。Robustive-ts 1.5.0 の公開後の形（D-46、D-47 と同じ確かめは、robustive-ts の手元のブランチに入った。先方の D-26、D-27。push は、まだ）。
