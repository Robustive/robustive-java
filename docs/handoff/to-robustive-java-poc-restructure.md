# 知らせ: 公開の型を組み直した版（robustive-java-poc 向け）

最終更新: 2026-12-22（6 節: 試作の返事。組み直しの版に、もう合わせてあった）

- 宛先: robustive-java-poc（試作。このライブラリを、composite build で読んでいる側）
- 出どころ: robustive-java。SPEC の D-27〜D-52（どれも、ユーザーの決定か、裁量で決めて SPEC に書いたもの）
- **版の場所: `main` に入った**（2026-12-22。ユーザーの指示。手元では `../robustive-java`。**push も公開もしていない**）。**試作が composite build で `main` の作業ツリーを読んでいるなら、次にビルドしたとき、今の試作のコードは、コンパイルできなくなる。** 前の形（組み直しの前）は、コミット `5e19108`。その形の作業ツリーを、`../robustive-java-before-restructure` に置いた（試作は使わなかったので、片づけた。試作の `java/settings.gradle.kts` は、性質 `robustiveJavaDir` で、読む先を変えられる。こちらは、設定を読んだだけで、試していない）。**2026-12-22: この文書の要点を、ユーザーの指示で、セッションの間の知らせで試作に送った**（受け箱に届いた、まで）
- 正: `docs/SPEC.md`。型と流れは、`docs/specifications/robustive-flow.md`。形の手本は、`examples/consumer/`（説明は、その `README.md`。層のパッケージ `domain`／`dependencies`／`implementation`／`presentation` に分けてある。D-50）
- 雛形（robustive-harness-ts）の Java の層は、この形に合っている（先方の `main` の `096b2a9`。手元では `../robustive-d`。先方は push 済み、と聞いた）。試作で、雛形を作り直して、組み立てて確かめてほしい（3 節）。始める時期は、ユーザーの指示で。先に読んで、困る所があれば、教えてほしい（4 節）
- 雛形の作るものの手本は、先方の `examples/app-java/java`、説明は、先方の `docs/specifications/scaffold-java.md` の 6 節
- 前のまとめ（[to-robustive-harness-ts-and-java-poc-changes.md](./to-robustive-harness-ts-and-java-poc-changes.md)。権限まわりだけ）は、この文書で置き換わる

## 1. 何が変わるか（手短に）

軸が、変わった（D-30）: Robustive-ts で**できること**を、実現する。**形**は、Java で単純にできる所は、単純にする。

| 今（`main`） | 組み直しの版 |
| --- | --- |
| `R r = new R(requirements, …)`、`r.messaging.listConversations.basics.シーン(値)` | **`R` のインスタンスを作らない。** `R.Messaging.ListConversations.Basics.シーン(値)`（型の入れ子を、クラスの名前でたどる） |
| シーンの record は、ユースケースの型の直下 | **コースの interface の中**（`ListConversations.Basics.シーン`）。**シーンの名前は、シナリオの全体で 1 つ**（同じ名前は、同じ処理。処理が違うなら、名前を書き分ける。D-51） |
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
        UsecaseFactory.of("messaging", "listConversations", ListConversationsAuthorizer::canAuthorize);
    sealed interface Basics extends ListConversations, Scenes.Basic {
      record システムは参加している会話の一覧を取得する() implements Basics {}       // 入口のシーンは、来た値だけ（名義を持たない）
      static Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する() {
        return FACTORY.create(new システムは参加している会話の一覧を取得する());
      }
    }
    sealed interface Goals extends ListConversations, Scenes.Goal { … }
  }
}

public final class BehaviorDelegates {                 // 雛形が生成する。入れ忘れが、コンパイルで止まる
  public record Deps(Messaging messaging) {            // ドメインごとに入れ子。中は、ユースケースごとの <Usecase>Behavior.Deps
    public record Messaging(ListConversationsBehavior.Deps listConversations) {}
  }
  public static DelegateMap of(Deps deps) {
    return DelegateMap.builder()
        .put(R.Messaging.ListConversations.FACTORY,
            () -> new ListConversationsDelegate(
                actor -> new ListConversationsBehavior(deps.messaging().listConversations(), actor)))
        .build();
  }
}
```

- 上の `BehaviorDelegates` は、先方の見本（`examples/app-java`）の形を、この文書の名前に写したもの。権限の表は、ユースケースごとの `<Usecase>Authorizer.canAuthorize`（static）を、`FACTORY` に渡す形（先方の生成物）。

- `new` なしは、流せる `Usecase`。`new` ありは、シーンの値（振る舞いが返すのは、こちら）。

### 2.2 使う側（入口）

```java
DelegateMap delegateMap = BehaviorDelegates.of(deps);                                 // 起動のとき、1 か所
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

- **入口の責務は、来た値の形のチェックだけ**（雛形の規約の決まり 9。robustive-harness-ts のユーザーの決定）。入口は、アクターを見ない。名義（`accountId`）を、シーンに足さない。データを引かない。名義と権限は、同じ名前のシーンの本体が、アクターから取る。外から受けるシーンは、来た値だけを持つ（**入口のシーンに名義を持たせている定義は、直しになる**）。入口がゴールを返すのは、形が悪いときだけ（そのときは、権限を確かめずに、そこで終わる）。サインインしていない人への 401 は、権限の表が断り、`unauthorized` の行き先で返す。**行き先のゴールを返すのは、だれでもない人（nobody）だけ。ほかの種別は、`unauthorized` が null を返し、権限なしの失敗 `FailureReason.NotAuthorized` で終わる。HTTP なら 403**（先方の規約の決まり 11。D-51。見本の `Service` と、`FailureReason` の javadoc の表も、401 から 403 に直した）。
- 実行の id は、振る舞いの中で `Usecase.currentId()`（流れの外で呼ぶと、例外。D-44）。
- **手で書く振る舞いの形が、変わる**（robustive-harness-ts のユーザーの決定。Inspector の behavior の書き方に寄せた）。上の 5 つのメソッドは、雛形の作る `<Usecase>Delegate` が実装し、手で書くクラスへ振り分ける。手で書くクラスは、何も継がない。

  ```java
  public final class ListConversationsBehavior {
    public ListConversationsBehavior(Deps deps, Actor actor) { … }   // アクターは、作るときに受ける。メソッドの引数に、actor は無い
    public final Endpoints endpoints = new Endpoints() { … };         // 入口。endpoints.<シーン>(入口の値)
    public final Unauthorized unauthorized = new Unauthorized() { … }; // 権限が無いときの行き先。書かなければ null
    public final Scenes scenes = new Scenes() {                        // コースを問わず、シーンの名前ごとに 1 つ
      @Override public Context<…> <シーン>(…) { … }                    // シーンの項目を、ばらして受ける
    };
  }
  ```

  - フィールドは 3 つ（`endpoints`、`unauthorized`、`scenes`）。コースごとのフィールド（`basics`、`alternatives`）は、無い（D-51）。メソッドの名前は、どこでも、シーンの名前そのまま。シーンを作る式は、コースつきのまま（`new ListConversations.Basics.<シーン>(…)`）。
  - `<Usecase>Delegate` が、入口と、権限が無いときの行き先を探すのは、シーンの名前だけ（D-52。こちらの手本は、この形。雛形の実物は、今はコースと名前の組で引いていて、変える頼みを出した所）。ライブラリのメソッドは、`course` を受けたまま。権限の表は、コースと名前の組で引く。
  - 権限が無いときの行き先を書けるのは、入口のあるシーンだけ。
  - `deps`、`actor` は、メソッドの中で使う（フィールドの初期化子の中でじかに読むと、`null`）。
  - 今の手書き（`<Usecase>BehaviorBase` を継ぐクラス）は、書き直しになる。

### 2.4 動きが変わる所

| 場面 | 動き |
| --- | --- |
| 流して終わった `Usecase` を、もう 1 回流す | `IllegalStateException`（D-47）。始めから流すなら、作り直すか `withId` |
| 振る舞いを 100 回より多く呼ぶ | 失敗（`StepLimitExceeded`）。要るなら、起動のとき `Robustive.setStepLimit(n)` |
| 振る舞いの `authorize` | `interactedBy`／`progress` を呼ぶたびに 1 回。表（`Authorizer`）は、まだ進んでいないときだけ（D-48） |
| 足した口 | `usecase.currentContext()`、`usecase.progress(actor)`（1 歩だけ。D-42）。ゴールで呼んだら `IllegalStateException`。指示つきで止まった所からは、`progress` で 1 歩進めて、`interactedBy` で続けられる（D-49） |

## 3. 試作に、頼みたいこと

1. 雛形を作り直し、組み直しの版（`main`。手元では `../robustive-java`）を composite build で読んで、コンパイルと試験を通す。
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

- 確かめた: `main` の、根 226 件、見本 26 件の試験（失敗 0、飛ばし 0。2026-12-22）。雛形の見本（先方の `examples/app-java`）が、組み直しの版の jar と合わせて、コンパイルでき、試験 7 件が通ったこと（先方が流した。こちらは、流していない。先方の形が、フィールド 3 つに変わる前の話。変わったあとの実物は、こちらは、読んだだけ）。
- 確かめていない: 試作で、組み立てること。エディタの補完が、`R.Messaging.…` で効くか。Robustive-ts 1.5.0 の公開後の形（D-46、D-47 と同じ確かめは、robustive-ts の手元のブランチに入った。先方の D-26、D-27。push は、まだ）。

## 6. 試作の返事（2026-12-22、セッションの間の知らせ。依頼は無い）

試作の言うこと（こちらは、流していない）:

- 試作は、組み直しの版に、もう合わせてあった（ブランチ `take-in-pb`。push していない）。3 節の 1〜3 は済み: 雛形を作り直し、手書きの振る舞い 17 個を、`<Usecase>Behavior(Deps, Actor)` と、フィールド 3 つの形に書き直した。入口は `R.FACTORIES.usecaseFrom(…)`（空なら 404）→ `usecase.set(delegates.get(usecase)).interactedBy(actor, recursive -> scope.runWithAutoClose(recursive))`。
- 試作が流した: こちらの `main` の `4e0302a` を読んで、`yarn java:check` が 0。その少し前の版で、試験 466 件（失敗 0、飛ばし 0）と、TypeScript のバックエンドと答えを比べる試験が 0。前の形の作業ツリーは、使っていない。
- 3 節の 4（手で触る確かめ）は、していない。
- 4 節の 5 つ（コードを読んだ見立て）: 1. 100 回より多く呼ぶシナリオは無い（どれも 4 歩以内）。2. 「フロントの中だけ」と「定義に無い」の言い分けは要らない。3. 振る舞いの中で `scenario` を使う所は無い。4. 同じ `Usecase` を 2 回流す所は無い。5. `complete` の中のトランザクションの文脈を当てにする所は無い。
- 入口と権限の順（`validateEntry` が先。D-27）: 試作のユーザーが、「Java は先に型の確かめが要る。言語の制約として、このままでよい」と決めた（2026-12-22）。そろえる頼みは、出さない。比べる試験では、知っている違いとして持つ（権限の無い人が、形の悪い値を送ったときだけ、TypeScript は 401、Java は入力の誤りのゴール）。
- `<Usecase>Delegate` の switch（D-52）は、雛形の側が変わったら、試作で作り直して追う。

