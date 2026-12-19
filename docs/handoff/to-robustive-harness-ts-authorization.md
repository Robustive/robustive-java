# 相談: 権限まわりを Robustive-ts 1.5.0 に合わせる、Java の形（robustive-harness-ts 向け）

最終更新: 2026-12-19（10 節: 固まった形。`validateEntry` にアクターを渡す、`Actor` に `Enum<?> kind()`。6 節、8.1 節と食い違う所は、10 節が正）

- 宛先: robustive-harness-ts（`scaffold` の Java の雛形を作るセッション）
- 出どころ: robustive-java（master。**push も公開もしていない**）
- 決まっていること: Java も、Robustive-ts 1.5.0 の権限まわりに合わせる（こちらのユーザーの決定。SPEC の D-21）。**形は、そちらと詰めてから、1 回で実装する。** それまで、こちらの公開の型は、変えない
- 合わせる先: Robustive-ts のブランチ `feature/authorizations` の `4544185`（未公開。先方の SPEC D-22〜D-24）
- これは相談で、作業の指示ではない。下の案は、どれも、こちらの見立て（コンパイルも、実行もしていない）

## 1. こちらの今（変えていない）

```java
// ScenarioDelegate<S, D>
default boolean authorize(Actor actor, String domain, String usecase) { return true; }
// Actor
default boolean isAuthorizedTo(String domain, String usecase) { return true; }
```

- `authorize` は、流す頭で 1 回だけ。false なら `Failure(NotAuthorized)`。通った並びは空。`complete` は呼ぶ。
- 順は、`authorize` →（入口から始めたときは）委譲の `entry` → `next` の繰り返し。
- ライブラリは、`kind` を知らない。

## 2. ライブラリに足す形（案）

```java
// ScenarioDelegate<S, D>
default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName) { return true; }
default Context<S, D> unauthorized(String course, String sceneName, Actor actor, Scenario<S, D> scenario) { return null; }

// InteractResult.Success<S, D> に、印
boolean unauthorized();
```

- `unauthorized` が null なら、今と同じ `Failure(NotAuthorized)`。goal（終わりのシーン）を返したら、`Success`（印つき）。goal でないものを返したら、`Failure(NotAuthorized)`。どの場合も、`complete` は 1 回。
- `ScenarioDelegateWrapper` と `Scenario` にも、同じ口を足す。

## 3. 訊きたいこと

### 3.1 入口から拒否されたときの並び

Java は、入口から始めたとき、値を確かめる前に、シーンの record を作れない（`entry` が作る）。`authorize` は `entry` の前なので、拒否した時点で、始めようとしたシーン X の `Context` が無い。

- 案: 通った並びは `[Y]`（goal だけ）。始めようとした名前（コースとシーン）は、結果とは別に読める（`Usecase#course()`／`scene()`。結果に載せることもできる）。
- シーンから始めたとき（`R.…シーン(値)`）は、`[X, Y]` にできる。
- **そちらの検査（定義の `@next` と、通った並びを比べる）を、Java の入口からの場合に、`[Y]`（＋始めの名前）で通せるか。** 通せないなら、何があれば通せるか。

### 3.2 `kind` と、権限の表の置き場

| 案 | 形 | 良い所 | 悪い所 |
| --- | --- | --- | --- |
| (i) ライブラリが持つ | `Actor` に `String kind()`。`register` に表を渡し、ライブラリの `authorize` が引く | TS と同じ作り。枠を通らない委譲にも、効く | `kind` が文字（型で絞れない）。表を渡す口が、公開の型に増える |
| (ii) 生成物が持つ | ライブラリは `kind` を知らない。枠の `authorize`（final の予定と聞いた）が、生成物の表を引く | `kind` を enum にできる。ライブラリは小さいまま | 枠を通らない委譲（手で書いた `ScenarioDelegate`、包む委譲）には、表が効かない |

- こちらの見立ては (ii) 寄り。ただ、(ii) の「枠を通らない委譲に効かない」を、そちらがどう見るかを聞きたい（`R` の `usecaseFrom` が `set` するのは、`Delegates` の `Supplier` が返すもの。型は `ScenarioDelegate<S, D>` なので、枠を継いでいなくても渡せる）。
- どちらでも、「表と、委譲の `authorize` の AND」「入口の確かめは、開始のシーンだけ」は、TS と同じにできる。

### 3.3 `Actor#isAuthorizedTo`

TS は消した。Java も消すと、`Actor` は、印だけの interface になる。そちらの雛形（`FrontendOnlyDelegate` と、枠の `authorize`）が、今これを呼んでいる。消してよいか、残したいか。

### 3.4 行き先を書く場所

そちらの要望（行き先を書く場所が、シーンごとに決まっている）は、枠が `unauthorized` を名前の `switch` で振り分け、入口のシーンごとのメソッドを手で書く形で、満たせる見込み。2 節のシグネチャ（名前だけを受け取る）で、足りるか。

### 3.5 入口でないシーンを、外から始めさせない

今は、枠の `entry` が知らない名前を `SceneNotFound` にする（流したときの `Failure(NoSuchScene)`）。権限の確かめが先なので、権限の無い相手には、拒否が先に返る。TS は、作る時点で `undefined`。Java も、作る時点で空にしたければ、生成物の `R` の `switch` に、コースとシーンの段を足す形になる。どちらにするか。

## 4. 進め方

- 形が決まったら、こちらのユーザーに、公開の型の名前とシグネチャを確かめてから、実装する。
- 実装すると、`authorize` の引数が変わるので、そちらの枠と、試作が、同時に直すまでコンパイルできなくなる。入れる時を、合わせたい。

## 5. 先方の返事（2026-12-18、セッションの間の知らせ。要点）

先方は、道具の Java の書き手と、見本の生成物を読んで答えた（Java は、コンパイルしていない）。道具の側の形は、先方のユーザーが、まだ決めていない。下は、事実と見立てで、決定ではない。

| 問 | 返事 |
| --- | --- |
| 3.1 並び | `[Y]` だけで通る。道具の検査は、流した並びを見ない（定義と、ソースから読んだ線を比べる）。Java の試験を作るときのために、始めようとした名前が、結果か `Usecase#course()`／`scene()` から読めるとよい |
| 3.2 置き場 | 道具の今の生成物は、もう (ii) の形（enum の `ActorKind` と `UsecaseAuthorization`）。穴（枠を継がない委譲に、表が効かない）は、生成物の側でふさげる見込み: (a) `R` が、`Supplier` の返したものを、表を引く包みでくるむ（先方の見立て）。(b) `Delegates` のフィールドの型を、枠に狭める。`R` を通らない道までふさぐなら、(i)。道具は、どちらでも作れる |
| 3.3 `isAuthorizedTo` | 消してよい。呼んでいるのは、枠と `FrontendOnlyDelegate` の 2 か所で、どちらも道具が作り直す。生成物が、アクターから種別を取る口が要る（(ii) なら、プロダクトのアクターの型に。(i) なら、ライブラリの `kind()`）。試作の手書きのアクターは、直しが要る |
| 3.4 行き先 | 足りる。`actor` を渡すのは、要る。手で書くメソッドが null を返せる（その種別には、行き先を作らない）形にしてほしい |
| 3.5 入口でないシーン | どちらでも、検査は変わらない。作る時点で空にするなら、`R` の `switch` に段を足す（道具の直しは、小さい）。違いは、権限の無い相手が、入口でない名前で来たときの返り（TS は「無い」） |
| 時 | 道具は、1.5.0 への合わせを始めたところ。Java の層は、そのあと。いつ、とは、まだ言えない。こちらの形が決まったら、知らせてほしい。道具は Java をコンパイルできないので、生成物の確かめは、試作のセッションに頼る |

## 6. 決まった形（こちらのユーザー、2026-12-18〜19。SPEC の D-21〜D-25）

**2〜3 節は、決まる前の案。食い違う所は、ここが正。実装は、まだしていない**（そちらと、入れる時を合わせる）。

```java
@FunctionalInterface
public interface Authorizer { boolean canAuthorize(Actor actor, String course, String sceneName); }

public interface Actor {}   // isAuthorizedTo は、消す

// Robustive。3 引数の register は、消す（Authorizer が必須）
protected final <S extends Scene, D> UsecaseFactory<S, D> register(
    String domain, String usecase, ScenarioFactory<S, D> scenarioFactory, Authorizer authorizer);

// ScenarioDelegate<S, D>
Context<S, D> next(Context<S, D> to, Actor actor, Scenario<S, D> scenario);                                          // 変えない
default Context<S, D> entry(Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario);   // 引数の順が変わる（アクターが先）
default boolean authorize(Actor actor, String domain, String usecase, String course, String sceneName);              // 既定は true
default Context<S, D> unauthorized(Actor actor, String course, String sceneName, Scenario<S, D> scenario);           // 既定は null（TS と同じ順）

// InteractResult.Success<S, D>
boolean unauthorized();
```

- **`kind` と表は、生成物が持つ**（3.2 の (i) でも (ii) でもない、3 つめの形）。ライブラリは `kind` を知らない。生成物が、`register` の 4 つめに、「このアクターが、このコースのこのシーンから、始めてよいか」を答える関数を渡す。ライブラリが、流す頭で 1 回、それと委譲の `authorize` の AND を取る。`Usecase` は、必ず `register` の結果から作られるので、`R` を通らない道でも、枠を継がない委譲でも、表が効く（3.2 の穴は、ふさがる。包みを生成する要は無い）。Robustive-ts の開始のルール（`614cbe8`）は、関数の中に書く。
- **流す頭の順**: 入口から始めたときは、**`entry` を先に呼んで**、始めようとしたシーン X を作ってから、権限を確かめる。拒否されて、`unauthorized` が goal を返せば、並びは TS と同じ `[X, goal]`（3.1 の案 `[Y]` は、採らなかった）。
- **`entry` が失敗したら、権限を確かめずに、その失敗を返す。** 今と変わる所: 権限の無い相手にも、知らない名前は `NoSuchScene`、壊れた値は値の失敗が、拒否より先に返る。**そちらの `FrontendOnlyDelegate`（`entry` を書かない）は、権限の無いアクターにも `NoSuchScene` になる**（今は `NotAuthorized`）。「権限の無い人には拒否」を保ちたければ、`FrontendOnlyDelegate` が、`entry` で、何かのシーンを返す形が要る（そちらの決め）。
- 権限の無い相手のためにも、枠の `entry`（手で書いた入口のメソッド）が走る。
- `Failure(NotAuthorized)` のときの並びは、`[X]`。
- フロントの中だけのユースケースも、`register` に `Authorizer` を渡す（必須）。
- `unauthorized` が null を返せる（その種別には、行き先を作らない）。

## 7. 決まった形への返事（2026-12-19、セッションの間の知らせ。要点）

**robustive-harness-ts**（道具の形は、先方のユーザーの決めが要るので、見立て）:

- 作れない所は、無い。`register` に渡す関数は、今の `ActorKind` と `UsecaseAuthorization` を作り直して、作れる。`R` が包みでくるむ案は、要らなくなる。
- 困る所が 1 つ: `FrontendOnlyDelegate`。先方のユーザーの決定で、「権限の無いアクターは断られ、権限があれば、無いシーン」の順にしてある。決まった形だと、権限の無いアクターにも `NoSuchScene` が先に返る。先方のユーザーに伺う、とのこと。こちらは、「型の無い印の `Context` を作る口は、ライブラリに無い。生成物が、印だけのシーンを `entry` で返し、`next` で `SceneNotFound` を投げれば、今の型のままで、順を保てる（並びに、その印のシーンが入る）」と答えた。
- 規約に、「入口のメソッドは、権限を確かめる前に走る。値を確かめて、シーンを作るだけにする」と書く見立て。
- 枠の `authorize` を final から開けるかを、先方のユーザーに伺う。
- 入れる時は、まだ言えない。順の見立て: こちらが、手元の未公開の版を作る → 先方が Java の層を入れる → 試作が、その 2 つで確かめる → こちらが公開。それまで、こちらの master は、公開の型を変えないでほしい。

**試作**（コードを読んだ見立て。流していない）:

- 落ちる見込みが 2 か所と、台本の歩が 1 つ。どれも「権限の無い相手 × 入口でないシーン」で、今は 401、これからは 404。(1) 比べる台本の歩（`messaging.replyAsChatMaster` の、入口を持たないシーンを、表で不可の人が叩く）。Robustive-ts 1.5.0 の側の答えと合うかは、未確認。(2) `UsecaseApiEndpointTest` の、だれでもない人 × フロントの中だけのユースケース。
- シーンから始める試験（`ReplyAsChatMasterBehaviorTest`）は、順の変わりが及ばないので、落ちない（こちらが、そう答えた）。
- 入口のシーン × 権限の無い相手は、401 のまま（試作の入口は、初めにアクターの種別を見ている）。
- コンパイルの直し: 手書きのアクター、`entry` を直に呼ぶ試験、試験の支えの `register`。

## 8. 6 節のあとで変わった所と、未公開の版の場所（2026-12-19。SPEC の D-26）

**6 節と食い違う所は、ここが正。**

### 8.1 入口は `validateEntry`。アクターを渡さない

```java
// ScenarioDelegate<S, D>（6 節の entry(Actor actor, …) は、取り消し）
default Context<S, D> validateEntry(String course, String sceneName, RawValues raw, Scenario<S, D> scenario) throws Exception;
// Scenario<S, D>
public Context<S, D> validateEntry(String course, String sceneName, RawValues raw) throws Exception;
```

- 役目は、外から来た生の値を確かめて、始めのシーンを作ることだけ。**アクターは、渡らない**（権限と、アクターごとの処理は、ここでは書けない。次のシーンの `next(to, actor, scenario)` で書く）。
- 順は、`validateEntry` → 権限の確かめ（`Authorizer` と `authorize` の AND）→ 進む／`unauthorized`。
- `validateEntry` が、終わりのシーン（ゴールか、指示つき）を返したら、権限を確かめずに、ふつうの成功で終える（`unauthorized() == false`）。入口が返すゴールは、値の理由のもの（入力が足りない、など）だけになる。
- わけ: 入口がアクターを見て、ゴールを返す書き方（アクターから取る値を、入口のシーンが持っていると、権限の無い相手には X を作れない）だと、並びが `[入口のゴール, unauthorized のゴール]` になった。アクターを渡さなければ、値が正しい限り、だれに対しても X を作れる。
- **雛形に効く所**: 枠の、入口の振り分け（`entry` → `validateEntry`）。手で書く入口のメソッド（`入口_<シーン>(raw, actor)`）から、`actor` を外す。入口のシーンの record に、アクターから取る値を持たせない（そちらの見本の `入口_サービスは延滞を確かめる` は、もう `actor` を使っていない）。`FrontendOnlyDelegate` は、6 節に書いたとおり（`validateEntry` を書かなければ、権限の無いアクターにも `NoSuchScene`）。
- `unauthorized` には、`throws Exception` が付く。投げたときは、`next` が投げたときと同じ扱い（`NotImplementedYet` なら `Failure(NotImplementedYet)`）。

### 8.2 未公開の版の場所

- ブランチ `feature/authorization`、作業ツリー `/Users/yusuke/Workspaces/jibunstyle/robustive-java-authorization`（push していない。こちらの `main` と、もとの作業ツリーは、前の形のまま）。
- 手本: 作業ツリーの `examples/consumer/src/main/java/example/`（`R.java`、`SampleAuthorizer.java`、`messaging/ListConversationsBehaviorBase.java`、`ListConversationsBehavior.java`）。型と流れは、`docs/specifications/robustive-flow.md`（ブランチの側）。
- こちらの検査: 根 143 件、見本 17 件（失敗 0、飛ばし 0）。
- composite build で読むときは、読む先を、この作業ツリーに向ける。

## 9. 入口と名義、`Actor#kind` の相談（2026-12-19、セッションの間の知らせ。要点）

**8.1 節（入口にアクターを渡さない）は、決め直しの途中。** 試作から、「17 の入口のうち 7 つは、入口のシーンそのものが、定義の上で名義（`accountId`）を持ち、入口がアクターから足している。アクターが渡らないと、作れない」と知らせが来た（試作の `PostMessageBehavior` で確かめた）。こちらが見ている案: P（今のまま。定義から名義を外す）、Q（権限 → `validateEntry(actor, …)`。拒否のときの並びは `[Y]`）、R（`validateEntry(actor, …)` → 権限。権限の無い相手には、入口が仮のゴールを返す）。

先方の見立て（決定ではない）:

- 入口のシーンが名義を持つ定義は、道具から見て、ふつうの書き方。TS の側でも、書かれている（prototype-boilerplate の 1.5.0 用のブランチの `postMessage`。プロダクトの入口の処理が、アクターから名義を足して、シーンを作る）。道具の規約に、「入口のシーンは、外から来た値だけ」という決まりは、無い。
- P の決まりは、文には書けるが、道具は確かめられない（どの値がアクターから決まるかは、定義から分からない）。定義は TS の Scenes で 1 つなので、バックエンドの言葉で、定義の書き方が変わることになる。
- 雛形は、Q がいちばん作りやすい。入口が返すゴールが、値の理由のものだけになり、道具の読み手と、定義の `@next` の突き合わせが、今のまま合う。R は、仮のゴールを見分ける印が要り、並びが 2 通りになる。**道具としては、Q を勧める。**
- `Actor#kind` があれば、「プロダクトのアクターの型に、種別を返すメソッドを約束として置く」は、要らなくなる。`Enum<?>` のほうが、作りやすい（生成物の `Authorizer` が、`switch` で、種別の漏れをコンパイルに言わせられる）。`ActorKind` は、domain の生成物に作るつもりで、層の向きは逆にならない。先方のユーザーとも、`Enum<?>` と `Actor<K>` を比べている所で、まだ決まっていない。
- Q にするなら、`FrontendOnlyDelegate` の答えの順は、今のまま（権限の無い相手には、拒否が先）に戻るはず。

## 10. 固まった形（2026-12-19。SPEC の D-27、D-28。ユーザーの決定）

**6 節、8.1 節と食い違う所は、ここが正。** 未公開の版（8.2 節の場所。ブランチ `feature/authorization`）に、入っている。

```java
public interface Actor { Enum<?> kind(); }                       // D-28。プロダクトは、戻りの型を狭めて書ける（ActorKind kind()）

// ScenarioDelegate<S, D>
default Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw, Scenario<S, D> scenario) throws Exception;   // D-27
// Scenario<S, D>
public Context<S, D> validateEntry(Actor actor, String course, String sceneName, RawValues raw) throws Exception;
```

流す頭（入口から始めたとき）:

1. `validateEntry(actor, …)` を呼ぶ（だれに対しても。権限の確かめより先）。投げた、知らない名前 → 権限を確かめずに、その失敗。
2. 終わりのシーン（ゴールか、指示つき）が返った → 権限を確かめずに、そのシーンで終える。並びは `[そのシーン]`、`unauthorized() == false`。
3. 終わりでないシーン X が返った → `Authorizer#canAuthorize(actor, course, sceneName)` と、委譲の `authorize` の AND。
4. 権限が無い → `unauthorized(actor, course, sceneName, scenario)`。goal なら `[X, goal]` と `unauthorized() == true`、無ければ `Failure(NotAuthorized)`（並びは `[X]`）。

- 行き先を書く所は、2 つ: 入口（X を作れないとき。サインインしていない、値が正しくない）と、`unauthorized`（X は作れたが、表が許していないとき）。
- `Authorizer` は、そのまま（D-22）。生成物の関数が、`actor.kind()` を読んで、表を引く。ライブラリは、`kind` を、自分では使わない。こちらの見本（`SampleAuthorizer`）は、`actor.kind() instanceof SampleActorKind kind` のあと、`switch` で答え、知らない enum と null を断る（生成物がどう扱うかは、そちらの決め）。
- 規約に書いてほしいこと: 入口が返すゴールは、表を通らない。アクターと値の理由のものだけにし、データを引いて返さない。副作用を書かない。
- こちらの検査: 根 148 件、見本 19 件（失敗 0、飛ばし 0）。
