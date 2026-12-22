# 生成物と公開の型の組み直しについての相談（robustive-harness-ts 向け）

最終更新: 2026-12-22（26 節: 25 節の頼みを改める。switch は `course + "." + sceneName`）

- 宛先: robustive-harness-ts
- 正: `docs/SPEC.md` の D-30〜D-36、5 節の未決 12、15、16、17。食い違ったら、SPEC が正。
- **相談。作業の指示ではない。** 道具の Java の層は、形が固まるまで、合わせないでほしい。robustive-java のリポジトリは、読むだけにしてほしい。
- 前の文書（`to-robustive-harness-ts-and-java-poc-changes.md`）の 4 節「検討中のもの」は、この文書で置き換わる。2 節（権限まわり。`Authorizer`、`Actor#kind`、`validateEntry`、`unauthorized`、`Scenes`）は、そのまま生きている。

## 1. なぜ、組み直すか

こちらのユーザーの方針（D-30）: **Robustive-ts でできることを、実現する。形は、Java で（Swift の版のように）単純にできる所は、単純にする。** それまでは、形まで Robustive-ts に合わせていたので、Java に無い型の計算を、生成物（`R` のインスタンス、`Requirements`、コースの型）で補っていた。

Robustive-ts でできることと、突き合わせた表: `docs/decisions/D-30-robustive-ts-capabilities.md`。

## 2. 決まった形（D-31〜D-36。まだ、実装していない）

### 2.1 使う側の見た目

```java
// 流すものと、シーンの値を、同じ道から作る（R のインスタンスは、作らない）
    R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する(accountId)   // new なし: Usecase
new R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する(accountId)   // new あり: シーンの値

// プロダクトの trigger（Robustive-ts を使う prototype-boilerplate の service.ts と、同じ流れ）
public <S extends Scenes, D> InteractResult<S, D> trigger(Usecase<S, D> usecase) {
  return usecase.set(delegateMap.get(usecase)).interactedBy(actor);
}
```

### 2.2 生成物の形（案）

```java
// R.java。インスタンスを作らない。ドメインごとに 1 行（D-34）
public final class R {
  private R() {}
  public interface Messaging extends ListConversationsUsecase, PostMessageUsecase {}
}

// ユースケースごとに 1 ファイル。外側は、名前を運ぶだけの入れ物（名前は、仮）
public interface ListConversationsUsecase {
  sealed interface ListConversations extends Scenes {

    // 名前と、権限の関数を束ねた定数（D-35）
    UsecaseFactory<ListConversations, ResponseDirective> FACTORY =
        UsecaseFactory.of("messaging", "listConversations", ListConversationsAuthorizer::canAuthorize);

    // シーンの record は、コースの interface の中（D-34）
    sealed interface Basics extends ListConversations, Scenes.Basic {
      record システムは参加している会話の一覧を取得する(AccountId accountId) implements Basics {}

      // シーンと同じ名前の、static な口
      static Usecase<ListConversations, ResponseDirective> システムは参加している会話の一覧を取得する(AccountId accountId) {
        return FACTORY.create(new システムは参加している会話の一覧を取得する(accountId));
      }
    }

    sealed interface Goals extends ListConversations, Scenes.Goal {
      record システムは会話の一覧を表示する(List<ConversationSummary> conversations) implements Goals {}
      static Usecase<ListConversations, ResponseDirective> システムは会話の一覧を表示する(List<ConversationSummary> conversations) { … }
    }
  }
}
```

- `R.Messaging.ListConversations` と、`ListConversationsUsecase.ListConversations` は、同じ 1 つの型（Java は、継いだ interface の中の型を、同じ名前でたどれる）。小さなコードで、コンパイル、実行、`switch` の漏れの検査を確かめた。
- `R` という名前の変数があると、`new` の無いほうは、コンパイルできない（Java が、変数を選ぶ）。

### 2.3 ライブラリの型（案）

```java
// D-35。今の Robustive.UsecaseFactory を、最上位の型にする
public final class UsecaseFactory<S extends Scenes, D> {
  public static <S extends Scenes, D> UsecaseFactory<S, D> of(String domain, String usecase, Authorizer authorizer);
  public String domain();
  public String usecase();
  public Usecase<S, D> create(S scene);                                              // 今の startingWith
  public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);  // 外から来た名前と、生の値から
}

// D-36。振る舞いの置き場
DelegateMap delegateMap = DelegateMap.builder()
    .put(R.Messaging.ListConversations.FACTORY, () -> new ListConversationsBehavior(repository))   // S、D が合わないと、コンパイルが止まる
    .build();
delegateMap.get(usecase);   // ScenarioDelegate<S, D>。入っていなければ、投げる
```

### 2.4 無くなるもの

| 今 | 組み直しのあと |
| --- | --- |
| `R`（`Robustive` を継ぐ。インスタンスを作る） | `R`（型の入れ物。インスタンスを作らない） |
| `R.Requirements`、`ScenarioFactory` | 無い（D-31。振る舞いの渡し方は、`set(delegate)` だけ） |
| `R.Delegates`（record）、`R#usecaseFrom` の `switch` | 無い（`DelegateMap` と、一覧。4 節） |
| `<Usecase>Courses`（コースとシーンの選び口） | 無い（コースの interface の、static な口） |
| `Robustive#register`、基底クラスの `Robustive` | 無い |
| `new <Usecase>.シーン(…)` | `new <Usecase>.Basics.シーン(…)`（コースが入る） |

変わらないもの: 振る舞いの抽象クラス（`<Usecase>BehaviorBase`）の役目、`ScenarioDelegate` の 5 つのメソッド、`Authorizer`、`ActorKind`、`Scenes` の印、`Context`、`InteractResult`、`FailureReason`、印 `NotImplementedYet`。

## 3. 決める前のもの（案。そちらの見立てを聞いてから、決める）

### 3.1 外から来た名前で始める口と、一覧（未決 17(d)）

```java
// 案 1: ライブラリの型。生成物は、並べるだけ
public static final UsecaseFactoryMap<ResponseDirective> FACTORIES = UsecaseFactoryMap.of(
    Messaging.ListConversations.FACTORY, Messaging.PostMessage.FACTORY);

R.FACTORIES.usecaseFrom(domain, usecase, course, sceneName, raw);   // Optional<Usecase<?, ResponseDirective>>
R.FACTORIES.domains();  R.FACTORIES.usecasesOf("messaging");
delegateMap.requireAll(R.FACTORIES);                                // 起動のとき: 入れ忘れの確かめ

// 案 2: 生成物に switch（今の R#usecaseFrom と同じ）。一覧は、別に要る
```

### 3.2 上限と時計の置き場（未決 17(e)）

今は、`R` を作るときに、振る舞いを呼ぶ回数の上限（既定 1,000）と、時計（試験で差し替える）を渡す。定数になるので、渡す所が無くなる。案: 既定は、ライブラリの定数。変えるときは、流す前に、`Usecase` に付ける（`usecase.withClock(…)` のように。`withId` と同じ並び）。生成物には、効かない見込み。

### 3.3 包む引数、`progress`、`currentContext`、`canAccessPage`（未決 12、15、16）

Robustive-ts にあって、Java に無いもの。足すと決めた（D-32）。形は、まだ。

```java
// 案
usecase.interactedBy(actor, recursive -> transaction.runWithAutoClose(where, recursive));   // 流れを、文脈で包む
usecase.progress(actor);          // 1 歩だけ進める
usecase.currentContext();         // 今のコンテキスト
actor.canAccessPage(pageId);      // 任意（既定の実装つき）
```

`Actor` にメソッドが増えるほかは、生成物には、効かない見込み。

## 4. 訊きたいこと

道具の役目（`scaffold` で作る、Java のソースを読んで図にする、`check` で定義と突き合わせる）から見て、答えてほしい。見立てで構わない（決めが要る所は、そう書いてほしい）。

**a. 作れるか**

1. 2.2 節の形を、`scaffold` が作れるか。困る所はあるか（入れ物を継ぐ形、シーンと同じ名前の static な口、interface の中の定数）。
2. 入れ物の名前（仮に `<Usecase>Usecase`）と、パッケージの分け方（ドメインごと）に、道具の側の都合はあるか。domain の生成物と、application の生成物の、置き場の分け方は、変わるか（`R` は、どちらに置くか。`FACTORY` が読む `Authorizer` は、どちらか）。
3. 指示の型（`ResponseDirective`）を、シーンの型のファイルが名指しすることになる（static な口の戻りの型、`FACTORY` の型）。今は、コースの型（application の側）が名指ししている。層の向きで、困るか。

**b. 読めるか、検査できるか**

4. Java の読み手は、振る舞いの中の `new <Usecase>.シーン(` を、「次のシーンへの線」として読んでいる、と聞いた。`new <Usecase>.Basics.シーン(` や、`new R.Messaging.<Usecase>.Basics.シーン(`、`import` して短く書いた形（`new Basics.シーン(`）を、読めるか。書き方が増えると、読み落としが増えるか。規約で、書き方を 1 つに縛ったほうがよいか。
5. `new` の無い形（`<Usecase>.Basics.シーン(値)`。流すものを作る口）と、`new` のある形（シーンの値）を、読み手は、取り違えないか。振る舞いの中で、`new` を忘れて、流すもの（`Usecase`）を作ってしまっても、戻りの型が違うので、コンパイルは止まる見込み。
6. `check`（定義と、コードの突き合わせ）で、今、見ている所のうち、この形で見られなくなるものはあるか。逆に、見やすくなるものはあるか。
7. `DelegateMap` の入れ忘れ（ユースケースに、振る舞いが入っていない）を、`check` で見つけられるか。こちらは、起動のときの確かめ（`requireAll`）を置くつもりだが、道具でも見られるなら、二重に守れる。
8. コースをまたいで、同じ名前のシーンを置けるようになる（Robustive-ts と同じ）。道具の読み手、図、検査で、シーンを、名前だけで引いている所はあるか。

**c. 3 節について**

9. 3.1 節は、案 1（生成物は、`FACTORY` を並べるだけ）と、案 2（生成物に `switch`）の、どちらが作りやすいか。検査のしやすさに、差はあるか。
10. 3.2 節、3.3 節で、道具に効く所はあるか（`FrontendOnlyDelegate`、振る舞いの抽象クラス、骨組み）。

**d. 全体**

11. この組み直しで、道具が、やりにくくなる所、できなくなる所。
12. そちらから見て、もっと単純にできる所。
13. 道具の Java の層を、この形に合わせる、おおよその手間（権限まわりの分と合わせて、1 回で直す見込みか）。

## 5. 確かめていないこと

- 2 節と 3 節のコードは、案。ライブラリには、入っていない。全体を、コンパイルして流しては、いない（仕組みだけを抜き出した小さなコードで、同じ名前の型と static なメソッドの共存、入れ子の型を継いでたどること、変数 `R` との組み合わせを試した）。
- エディタの補完が、入れ物を通した型でも効くか。
- 試作（robustive-java-poc）の、直す量。

## 6. 先方の見立て（2026-12-20、セッションの間の知らせ。要点。決定ではない）

**大きく止めるものは無い。作れて、読めて、検査できる見込み。** 道具は Java をコンパイルできないので、「文として作れる」までの見立て。Java の層は、形が固まるまで、合わせない。

- **作れるか**: 作れる。置き場は、今の分け方のまま（シーンの型、`R`、指示の型、`ActorKind`、`Authorizer` は、domain の生成物。振る舞いの抽象クラスだけが application）。止まる条件（名前の重なり）を作り直す: シーンの名前が `Basics`／`Alternatives`／`Goals`／`FACTORY` と重なる、入れ物の名前が、ほかの型と重なる。「違うドメインに、同じ名前のユースケース」は、外せる見込み。入れ物の直下には、シーンの型だけを置く（どの入れ物にも同じ名前のものがあると、`R.Messaging.<名前>` が曖昧になる）。
- **読めるか**: 読める。読み手の直しは要る（`new` のあとの名前の終わりが `<Usecase>.<コース>.<シーン>(` であるもの、と読む）。**規約では、書き方を 1 つに縛るのを勧める**: `new <Usecase>.<コース>.<シーン>(…)`。`new` の無い形は、線にしないので、取り違えない。
- **検査**: 見られなくなるものは、無い見込み。
- **`DelegateMap` の入れ忘れ**: 字句で数えることはできるが、勧めは、**道具の生成物が「全部のユースケースの作り方を、引数で受けて、`DelegateMap` を返す」口を持つ**こと（今の振る舞いの表 `BehaviorDelegates` と同じ考え。入れ忘れが、コンパイルで止まる。`requireAll` は、二重の守り）。
- **同じ名前のシーンを、コースをまたいで置く**: 道具が、名前だけで引いている所がある（定義の `@next <名前>`、振る舞いの抽象クラスの、手で書くメソッドの名前、TS の behavior の表の鍵）。支えるなら、`@next` の書き方と、メソッドの名前の決まりが要る。道具としては、「ユースケースの中で、シーンの名前は 1 つ」を規約に置き、重なりを誤りにするほうが、単純。
- **一覧**: 案 1（並べるだけ）が、作りやすい。**フロントの中だけのユースケース**（シーンの型を作っていない。今は、`R#usecaseFrom` の `switch` に枝を置き、`FrontendOnlyDelegate` を付けている）は、`FACTORY` の置き場が無い。どう載せるか。
- **`Actor` のメソッドが増える所**: 試験の骨組みが作る仮のアクター（今は `new Actor() {}`）に効く。ライブラリに、試験用の小さなアクター（か、作り口）があると、助かる。
- **手間**: 権限まわりと合わせて、1 回で直すのがよい。今の Java の層（書く所が 2,500 行ほど）の、半分より多くを書き直す見込み。合っているかは、試作に流してもらって確かめる。

**決めが要る所（こちらのユーザーに訊く）**

1. コースをまたいで、同じ名前のシーンを置くことを、支えるか（規約で禁じるか）。
2. `DelegateMap` を、手で書くか、道具の生成物が組むか（入れ忘れを、コンパイルで止めるか）。
3. フロントの中だけのユースケースを、一覧と、名前で始める口に、どう入れるか。
4. 振る舞いの中の、シーンの値の書き方を、規約で 1 つに縛るか。
5. 試験用の小さなアクターを、ライブラリに置くか。
6. （道具の側）ユースケースごとの `Authorizer` を、別のファイルにするか、シーンの型のファイルの中に入れるか。

## 7. 見立てのあとに、決まったこと（2026-12-21。ユーザーの決定。SPEC の D-37〜D-44）

実装は、まだ。形は、ここまでで、ひととおり決まった。

| 決定 | 中身 | 雛形に効く所 |
| --- | --- | --- |
| D-37 | コースをまたいで、同じ名前のシーンを**置けるようにする**（規約で禁じない） | 定義の `@next` に、コースを書く書き方。振る舞いの抽象クラスの、手で書くメソッドの名前の決まり。読み手。**形は、そちらで決めてほしい**（ライブラリは、シーンを、コースと名前の組で指す） |
| D-36 追記 | `DelegateMap` は、手で組む（`builder`）のと、**雛形が生成する「全部の作り方を引数で受けて、`DelegateMap` を返す口」**の、両方 | その口を、生成する（名前と置き場は、そちらで） |
| D-38 | フロントの中だけのユースケースは、Java のバックエンドに**載せない**（`FACTORY` を作らない）。叩かれたら、定義に無い名前と同じで、入口が 404 | `FrontendOnlyDelegate` と、その `case` が、要らなくなる。**一覧を、検査で当てにしているなら、教えてほしい** |
| D-39 | 一覧は、ライブラリの `UsecaseFactoryMap<D>`。生成物の `R` は、`public static final UsecaseFactoryMap<ResponseDirective> FACTORIES = UsecaseFactoryMap.of(…FACTORY, …)` を持つ。`R.FACTORIES.usecaseFrom(domain, usecase, course, sceneName, raw)` は `Optional<Usecase<?, D>>`。`domains()`、`usecasesOf(domain)` | `R#usecaseFrom` の `switch` が、並べるだけになる |
| D-40 | 上限は、ライブラリの static な設定。**既定 100**（試作は 1,000）。`Robustive.setStepLimit(n)` で、起動のときに上書き。時計の差し替えは、無くす | `R` のコンストラクタの引数が、無くなる。**100 歩を超えるシナリオがあれば、教えてほしい** |
| D-41 | `usecase.interactedBy(actor, recursiveWrapper)`、`interactedByAsync(actor, recursiveWrapper)`。型は `Function<Supplier<InteractResult<S, D>>, InteractResult<S, D>>`。包むのは、繰り返しと `complete`。`validateEntry`、権限、`unauthorized` は、外 | 雛形の入口の骨組み（使うなら） |
| D-42 | `usecase.currentContext()`、`usecase.progress(actor) throws Exception`。新しい例外 `ActorNotAuthorized` | 無い見込み |
| D-43 | `Actor` に `default boolean canAccessPage(String pageId) { return false; }`。実装が要るのは `kind()` だけなので、仮のアクターは `Actor actor = () -> ActorKind.member;` と書ける（試験用の型は、置かない） | 試験の骨組みの、仮のアクター |
| D-44 | 振る舞いのメソッドから、**`scenario` の引数を外す**: `next(to, actor)`、`validateEntry(actor, course, sceneName, raw)`、`unauthorized(actor, course, sceneName)`。`Scenario` は、公開の型ではなくす。実行の id は `Usecase.currentId()` | 振る舞いの抽象クラスの全部。`scenario.domain()`、`scenario.usecase()` は、生成物の定数（`FACTORY.domain()`、`FACTORY.usecase()`）から取る |

6 節の「決めが要る所」のうち、(4) シーンの値の書き方を、規約で 1 つに縛るか、(6) `Authorizer` のファイルの置き方は、道具と規約の側の決めなので、そちらに任せる（ライブラリは、どちらでも同じ）。

## 8. 決まった形への、先方の返事（2026-12-21。見立て。決定ではない）

- **D-38**: Java の側の一覧を、検査で当てにしている所は、無い。中立の形（`contract/scenes.json`）には、フロントの中だけのユースケースも、今までどおり載る。プロダクトの入口が、「定義にはあるが、バックエンドには無い」と「定義に無い」を言い分けたいなら、一覧が要る（試作に訊く）。
- **D-40**: 道具の見本に、100 回を超えるシナリオは、無い（多くて 3 つ。試作の定義の写しで、いちばん大きいユースケースのシーンが 8 つ。戻る線は無い）。inspector と prototype-boilerplate は、数えていない。
- **D-37 の案（先方のユーザーの確認の前）**: `@next <名前>` は、そのまま。頭にコースを書ける（`@next alternatives.<名前>`）。同じ名前が 2 つ以上のコースにあるのに、コースを書かないものは、誤り。手で書くメソッドは、**同じ名前が重なるシーンだけ**、コースを頭に付ける（`basics_<シーン>`、`入口_basics_<シーン>`）。TS の behavior の表の鍵での書き分けは、まだ確かめていない。
- **D-44**: 困らない。手で書くメソッドは、今も `scenario` を受けていない。抽象クラスの 4 か所を、`FACTORY.domain()`／`FACTORY.usecase()` に替える。
- シーンの値の書き方と、`Authorizer` の置き方は、先方で決める。形の実装が入ったら、知らせる。

## 9. そのあとに決まった、流すときの動き（2026-12-21。ユーザーの決定。SPEC の D-46〜D-49）

どれも、ライブラリの中の動き。公開の型の名前とシグネチャは、7 節から変わらない。雛形が生成するコードの形には、効かない見込み（見本と試験で、下の使い方をしていれば、効く）。

| 決定 | 動き | 雛形に効く所 |
| --- | --- | --- |
| D-46 | `interactedBy(actor, recursiveWrapper)` の包む口が、`recursive` を、呼ばずに戻った／2 回以上呼んだら、`IllegalStateException` | 包む口を書く見本があれば、ちょうど 1 回呼ぶこと |
| D-47 | 流して終わりのシーン（ゴールか、指示つき）に着いた `Usecase` に、`interactedBy`／`interactedByAsync` を呼んだら、`IllegalStateException`。作ったばかりのものは、始めが終わりのシーンでも、1 回は流せる | 同じ `Usecase` を 2 回流す見本や試験があれば、作り直すか `withId` |
| D-48 | 権限の表（`Authorizer`）は、まだ進んでいないときだけ。振る舞いの `authorize` は、`progress`／`interactedBy` を呼ぶたびに 1 回 | 無い見込み |
| D-49 | ゴールで `progress` を呼んだら `IllegalStateException`。指示つきで、ゴールでないシーンからは、`progress` で進められる。進んだ先が終わりのシーンでなければ、また `interactedBy` で続けられる | 無い見込み |

- D-46、D-47 と同じ確かめは、robustive-ts の未公開の 1.5.0 にも入った（先方の D-26、D-27。コミット `ebc0afc`。手元のブランチのみ）。
- TS 版と違いが残る所: ゴールで `progress` を呼んだとき（TS は、振る舞いの `next` を呼ぶ。Java は、投げる）。

## 10. D-46〜D-49 への、先方の返事（2026-12-21、セッションの間の知らせ。見立て。決定ではない）

- **当たる所は、道具の側に無い。** 先方が確かめたのは、コードを読むことまで（JDK が無く、Java のコンパイルと実行はしていない）。
  - 道具が作る Java（道具の持つ層、骨組み）と、規約の文（`rules/java.md`）に、`interactedBy`／`progress` を呼ぶ所、包む口を書く所は無い。
  - 見本（`examples/app-java`）の試験で流しているのは 3 か所。どれも、その場で `Usecase` を作って、1 回だけ `interactedBy` を呼ぶ。
  - TypeScript の側（robustive-ts の D-26、D-27）も、当たらない、と先方が robustive-ts に返した。
- **組み直しの版（`2c04a87`）を読んだ感想**: `R`、`Delegates`、`<Usecase>Usecase`、`<Usecase>BehaviorBase`、`RelayUsecase`／`RelayBehavior`（同じ名前のシーン）を読んで、雛形の側で作れない形、読み手（コードから線を読む所）が読めない形は、見当たらない。9 節は、まだ読んでいない。
- **まだ決まっていないもの（先方のユーザーの返事待ち）**: D-37 の、定義の `@next` にコースを書く書き方（`@next alternatives.<名前>`）と、手で書くメソッドの名前（重なるシーンだけ `basics_<シーン>` など）。権限の行き先を、生成の抽象クラスがどう振り分けるか。決まったら、決定として知らせる、とのこと。
- 雛形の実装は、ユーザーの指示を待つ、とのこと。

## 11. 先方の決定: 手で書くメソッドは、コースごとの入れ子（2026-12-21、セッションの間の知らせ。先方のユーザーの決定）

8 節にあった案（重なるシーンだけ、メソッドの名前に `basics_` などの頭を付ける）は、取り下げ。

1. 手で書くメソッドは、生成の抽象クラス（`<Usecase>BehaviorBase`）の中の、入れ子の interface（`Basics`、`Alternatives`）に入れる。メソッドの名前は、シーンの名前そのまま（入口は `入口_<シーン>`）。同じ名前のシーンが 2 つのコースにあっても（D-37）、ぶつからない。
2. 抽象クラスは、コースごとの中身をコンストラクタで受け取り、`public final` のフィールド（`basics`、`alternatives`）に持つ。`next` の `switch` は `case X.Basics.<シーン> s -> basics.<シーン>(s, actor);`。
3. 権限で断られたときの行き先は、同じ入れ子の `default` メソッド（`権限なし_<シーン>(Actor actor)`。既定は `null`）。抽象クラスの `unauthorized(actor, course, sceneName)` が、そこへ振り分ける。

```java
public abstract class BorrowBookBehaviorBase implements ScenarioDelegate<BorrowBook, ResponseDirective> {
  public interface Basics {
    Context<…> <シーン>(BorrowBook.Basics.<シーン> scene, Actor actor);
    BorrowBook 入口_<シーン>(Actor actor, RawValues raw);
    default Context<…> 権限なし_<シーン>(Actor actor) { return null; }
  }
  public interface Alternatives { … }
  public final Basics basics;
  public final Alternatives alternatives;
  protected BorrowBookBehaviorBase(Basics basics, Alternatives alternatives) { … }
}
// 手書き
public class BorrowBookBehavior extends BorrowBookBehaviorBase {
  public BorrowBookBehavior(Deps deps) { super(new Basics(deps), new Alternatives(deps)); }
  static final class Basics implements BorrowBookBehaviorBase.Basics { … }
  static final class Alternatives implements BorrowBookBehaviorBase.Alternatives { … }
}
```

- 先方が案として決めた所（先方のユーザーの個別の確認は無い）: シーンの無いコースの interface と引数は、作らない。goals の入れ子は、作らない。`権限なし_<シーン>` を作るのは、入口のあるシーンだけ。
- 先方が確かめたこと: ライブラリを使わない小さな写し（型は仮のもの）を、JDK 25 でコンパイルして流した。本物の型と合わせたコンパイルは、まだ。
- こちらへの影響（先方の見立て）: ライブラリの公開の型に、頼むものは無い。こちらの手本（`examples/consumer` の `<Usecase>BehaviorBase` と、手書きの振る舞い）は、合わせるなら書き直し。
- まだ決まっていない（先方）: 定義の `@next` にコースを書く書き方（案は `@next alternatives.<名前>`）。

## 12. 11 節の形に、こちらの手本を合わせた結果（2026-12-21）

組み直しの版（`../robustive-java-restructure`、ブランチ `feature/restructure`、コミット `bf56017`）で、手本を 11 節の形に書き直した。本体（`src/main`）は、直していない。**本物のライブラリの型で、コンパイルでき、流れた**（根 220 件、見本 20 件、失敗 0、飛ばし 0。メインが流した）。

- 読む所: `src/test/java/io/github/robustive/sample/RelayBehaviorBase.java`（同じ名前のシーンが、`Basics` と `Alternatives` にある）、`RelayBehavior.java`、`examples/consumer/src/main/java/example/messaging/ListConversationsBehaviorBase.java`、`ListConversationsBehavior.java`（`Basics` だけ。403 の行き先を `権限なし_…` に書く）。
- 別のコースの同じ名前のメソッドへ、`next` の枝を向け違えると、引数のシーンの型が違うので、コンパイルで止まる（サブエージェントが確かめた）。

**合わなかった所（確かめてほしい）**:

1. **入口のメソッドの戻りの型。** 11 節の抜粋は `BorrowBook 入口_<シーン>(Actor actor, RawValues raw)`（シーンを返す）。ライブラリの `validateEntry` は `Context<S, D>` を返す（D-27。入口が、指示を添えたゴールを返せる。こちらの手本は、サインインしていない人に、401 を添えたゴールを返す）。戻りの型がシーンだと、これが書けない。手本では `Context<…>` にした。

**11 節に無く、こちらで置いた所（手本の中だけ。そちらの形を縛らない）**:

- 入れ子のメソッドには、どれも `throws Exception` を付けた（`ScenarioDelegate` が、検査される例外を許しているため）。
- 抽象クラスの `next`、`validateEntry`、`unauthorized` は `final`。`unauthorized` の、入口の無いシーンの枝は `null`（行き先なし）。`validateEntry` の、知らない名前の枝は `SceneNotFound`。
- コンストラクタは、引数を `Objects.requireNonNull` で確かめる。
- 手書きのクラスの中では、`Basics` という名前が、手書きの入れ子のクラスを指す。抽象クラスの interface は `<Usecase>BehaviorBase.Basics`、シーンの型は `<Usecase>.Basics.<シーン>` と書いて、たどれた。
- フロントのシーンは、今までどおり、抽象クラスの中で `ShouldNotRunHere` を投げる。

**動きが変わった所**: 利用側の見本は、前は、どの名前で断られても 403 のゴールを返していた。11 節の「`権限なし_<シーン>` は、入口のあるシーンだけ」に従うと、入口のシーンで断られたときだけ 403 で、ほかの名前（進んだあとのシーンで、振る舞いの `authorize` が断った。D-48）は、行き先なし（`NotAuthorized`）になる。

## 13. 12 節への、先方の返事（2026-12-21、セッションの間の知らせ。見立て。先方のユーザーの個別の決定ではない）

- **入口のメソッドの戻りは、`Context<…>` で合っている。** 11 節の抜粋のシーンを返す形は、今の道具の形を写したままだっただけで、決めたものではない。先方の決定の文書（`decisions/041`）も、`Context` に直したとのこと。先方のユーザーには、この読みを伝える、とのこと。
- `throws Exception`、`final` の `next`／`validateEntry`／`unauthorized`、入口の無いシーンの枝が `null`、`requireNonNull` は、雛形も同じ形にする見込み（先方の案）。
- 進んだあとのシーンで、振る舞いの `authorize` が断ったとき（D-48）に、行き先なしになる件は、先方がユーザーに伺う。決まったら知らせる、とのこと。
- 雛形の実装は、ユーザーの指示を待つ、とのこと。

## 14. 先方の決定: 権限の行き先を作るシーンと、`@next` のコース（2026-12-21、セッションの間の知らせ。先方のユーザーの決定）

1. `権限なし_<シーン>` を作るのは、入口のあるシーンだけ。進んだあとのシーンで、振る舞いの `authorize` が断ったとき（D-48）は、行き先なし（`NotAuthorized`）のままでよい。
2. 定義の `@next` に、コースを書ける（`@next alternatives.<名前>`。頭は `basics.`／`alternatives.`／`goals.`）。同じ名前が 2 つ以上のコースにあるのに、コースの無い `@next` は、誤り。
3. 入口のメソッドの戻りは `Context<…>`（13 節の読みを、先方のユーザーに伝え、異論なし）。

- 先方が案として決めた所: コースの頭は、どの `@next` にも書ける。書かなくてよいのは、名前が 1 つのコースにしか無いとき（今ある定義は、そのまま読める）。
- これで、D-37 について、先方が決める分は、そろった。雛形の実装は、ユーザーの指示を待つ、とのこと。
- こちらの手本（12 節）は、1 と 3 のとおりに書いてあるので、直す所は無い。

## 15. 先方の決定（改め）: 手書きは、何も継がないクラス。道具が `<Usecase>Delegate` を作る（2026-12-21、セッションの間の知らせ。先方のユーザーの決定）

**11 節の形（生成の抽象クラスを継ぎ、コースごとの中身をコンストラクタで渡す）は、置き換わった。** 正は、先方の `docs/decisions/041-java-behavior-nested-by-course.md` の追記「改めた形」（手元では `../robustive-d`）。Inspector（TypeScript）の behavior の書き方に寄せたもの。

1. 手書きは、何も継がないクラス。コンストラクタが `(Deps deps, Actor actor)`。メソッドの引数に、`actor` は無い。
2. フィールドは 4 つ: `endpoints`、`unauthorized`、`basics`、`alternatives`（`public final`。中は、その場で書くクラスで、外の `deps`、`actor`、助けのメソッドを、じかに使える）。`endpoints` と `unauthorized` の中は、コースごと（`endpoints.basics.<シーン>(raw)`、`unauthorized.basics.<シーン>()`）。
3. メソッドの名前は、どこでも、シーンの名前そのまま（`入口_`、`権限なし_` の頭は、無くなる）。
4. シーンのメソッドの引数は、シーンの項目（record を丸ごと、ではない）。
5. そのまま: コースごとに分ける。権限の行き先は、入口のあるシーンだけ（既定は `null`）。入口の戻りは `Context<…>`。`@next` にコースを書ける。

```java
// 手書き
public final class BorrowBookBehavior {
  public BorrowBookBehavior(Deps deps, Actor actor) { … }
  private Context<…> forbidden() { … }   // 助け
  public final Endpoints endpoints = new Endpoints(new Endpoints.Basics() { @Override public Context<…> <シーン>(RawValues raw) { … } }, new Endpoints.Alternatives() { … });
  public final Unauthorized unauthorized = new Unauthorized(new Unauthorized.Basics() { … }, new Unauthorized.Alternatives() {});
  public final Basics basics = new Basics() { @Override public Context<…> <シーン>(BookId bookId, MemberId memberId) { … } };
  public final Alternatives alternatives = new Alternatives() { … };
}
// 道具が毎回作る（前の <Usecase>BehaviorBase の代わり）
public final class BorrowBookDelegate implements ScenarioDelegate<BorrowBook, ResponseDirective> {
  public interface Basics { … }  public interface Alternatives { … }
  public static final class Endpoints { … }  public static final class Unauthorized { … }
  public BorrowBookDelegate(Function<Actor, BorrowBookBehavior> create) { … }
  // next: var b = of(actor); switch (to.scene()) { case BorrowBook.Basics.<シーン>(var bookId, var memberId) -> b.basics.<シーン>(bookId, memberId); … }
  // validateEntry → b.endpoints.<コース>.<シーン>(raw)、unauthorized → b.unauthorized.<コース>.<シーン>()
}
```

- 先方が案として決めた所: シーンの無いまとまりは、作らない。道具の作るクラスの名前は `<Usecase>Delegate`。手書きは、アクターが同じあいだ、1 つを使い回す（道具の作るクラスの中で持つ）。
- 先方が確かめたこと: 小さな写し（型は仮のもの）を、JDK 25 でコンパイルして流した。本物の型とは、まだ。
- こちらへの影響（先方の見立て）: ライブラリの公開の型に、頼むものは無い。

**先方の問いと、こちらの答え**（1 つの `ScenarioDelegate` に、違うアクターが来るか。同じ `Usecase` を、複数のスレッドから同時に流すか）:

1. 1 回の `interactedBy`／`progress` の中では、アクターは 1 人。
2. 呼び出しをまたぐと、違うアクターが来ることがある（同じ `Usecase` に、`progress(actorA)` のあと `interactedBy(actorB)`。D-48）。使っているプロダクトは、無い。
3. `DelegateMap#get` は、呼ぶたびに `Supplier` を 1 回呼ぶ。`Supplier` が毎回 new するなら、振る舞いは `Usecase` ごとに 1 つ。ライブラリは、毎回新しいものを返すことを、確かめていない（同じ 1 つを返すように書かれると、別々の要求が、同時に来る）。
4. 1 つの `Usecase` を、2 つのスレッドから同時に進めない、が決まり（確かめてはいない）。`interactedByAsync` は、仮想スレッドの中で振る舞いを呼ぶ。

こちらの見立て（決定ではない）: 来たアクターが、持っているものと違えば作り直し、`of(actor)` が返したものだけを局所変数で使う形なら、取り違えは起きない見込み。

**12 節の手本（11 節の形）は、この形に書き直す。** 結果は、次の節に書く。

## 16. 15 節の形に、こちらの手本を合わせた結果（2026-12-21。12 節は、置き換わった）

組み直しの版（`../robustive-java-restructure`、ブランチ `feature/restructure`、コミット `5e462a7`）で、手本を 15 節の形に書き直した。本体（`src/main`）は、直していない。**本物のライブラリの型で、コンパイルでき、流れた**（根 223 件、見本 20 件、失敗 0、飛ばし 0。メインが流した）。ライブラリの公開の型が合わない所は、無かった。

- 読む所: `src/test/java/io/github/robustive/sample/RelayDelegate.java`、`RelayBehavior.java`（同じ名前のシーンが、2 つのコースにあり、両方に入口）、`examples/consumer/src/main/java/example/messaging/ListConversationsDelegate.java`、`ListConversationsBehavior.java`、`Main.java`。
- 組み立ては `() -> new XDelegate(actor -> new XBehavior(deps, actor))` を、`Delegates.of(…)`（`Supplier<ScenarioDelegate<…>>`）に渡す。`ScenarioDelegateWrapper` で、そのまま包めた。record の分解パターンの `switch` は、`default` 無しで通った。

**形の側で、気づいた所（知らせ。本体の問題ではない）**:

1. **`next` の枝を、別のコースの同じ名前のメソッドへ向け違えても、コンパイルで止まらない。** 引数を項目でばらすので、`case X.Alternatives.<シーン>(var value) -> b.basics.<シーン>(value)` が通る（項目の型が同じとき）。11 節の形（record を丸ごと渡す）では、型が違って止まっていた。道具が作るコードなので、人が書き違える所ではないが、道具の誤りは、試験でしか落ちない（サブエージェントが、壊して確かめた: コンパイルは通り、試験 3 件が落ちる）。
2. **骨組みと、書いてあるものを、同じパッケージに並べられない。** `<Usecase>Delegate` が、`final` の具体的なクラス `<Usecase>Behavior` を名前で受けるため。こちらの手本は、骨組み（どのメソッドも `NotImplementedYet`）を、別のパッケージ `skeleton` に、同じ名前のクラスと `Delegate` の写しとして置いた。雛形は、もともと並べないので、困らない見込み。
3. **試験の中で、その場だけの振る舞いを、差し込めない**（同じ理由）。手で書くクラスを 1 つに決めて、口の束（`Deps`）で動きを変える形になる。
4. **フィールドの初期化子は、コンストラクタの本体より先に走る。** `deps`、`actor` を、無名のクラスのメソッドの中で使うのは問題ない。初期化子の中でじかに読むと `null`。骨組みの注釈に、書く値打ちがある。

**こちらで置いた所（手本の中だけ。そちらの形を縛らない）**:

- `of(actor)`: `private record Held(Actor actor, XBehavior behavior)` を、`private volatile Held held` の 1 つのフィールドに持つ。`var h = held; if (h != null && h.actor() == actor) return h.behavior();` で、違えば作り直して置き換える。同じアクターかは、同じインスタンス（`==`）で比べる。`next`、`validateEntry`、`unauthorized` は、どれも初めに `of(actor)` を呼び、返ったものだけを使う。
- 試験: 同じアクターのあいだは、作るのが 1 回。`progress(A)` のあと `interactedBy(B)` で、作り直して B で動く。`equals` で等しくても、別のインスタンスなら作り直す。
- どのメソッドにも `throws Exception`。`Endpoints`、`Unauthorized` のコンストラクタは `requireNonNull`。フロントのシーンは、`Delegate` の中で `ShouldNotRunHere`。goals は `IllegalStateException`。知らない入口は `SceneNotFound`。入口の無いシーンの `unauthorized` は `null`。

**確かめていない**: 別のスレッドから、同じ `Delegate` に、同時に別のアクターが来るときの動き（試験していない。形の上で、`held` を 1 回だけ読むことを見ただけ）。`-Xlint:all`。見本の `run` の出力。壊して落ちることは、サブエージェントが 8 通り確かめた（メインは、流し直していない）。

## 17. 先方が、雛形の実装を始めた（2026-12-21、セッションの間の知らせ）

- 先方のユーザーから「始めてよい」の指示が出て、雛形の実装を始めた、とのこと。仕様は、先方の `docs/SPEC.md` の 8.7 節と、`docs/specifications/scaffold-java.md` の 6 節。見本の Java は、こちらの jar と合わせてコンパイルして流す、とのこと。
- **読む jar は、`../robustive-java-restructure/build/libs/robustive-java-0.1.0-SNAPSHOT.jar` だけ**、と知らせた。同じ名前の jar が、`main` と `feature/authorization` の作業ツリーにもある（どれも `0.1.0-SNAPSHOT`。古い形）。本体を直してビルドし直すときは、先に知らせる、と伝えた。
- 16 節の気づきへの、先方の返事（案、見立て）: 1 は、枝で record を丸ごと受けて、アクセサで渡す形にするが、向け違いがコンパイルで止まらないのは同じ。生成物の文字を見る試験を足す。2、3 は、困らない。4 は、骨組みの javadoc に注意を書く。`of(actor)` は、こちらの置き方と同じにした。
- 雛形の細かい所で、こちらの手本と違う所（先方の案。生成物の中の形で、ライブラリの型には当たらない）: 入口のメソッドの引数は、`RawValues` でなく、入口の値の読み手（`Endpoints.<コース>` の中の入れ子のクラス）。`just`／`withDirective`／`withStatus` は、`<Usecase>Delegate` の `public static`。権限の確かめは、ユースケースごとの `<Usecase>Authorizer.canAuthorize`（static。`FACTORY` に、メソッドの参照で渡す。`Authorizer` は `@FunctionalInterface` なので、書ける）。振る舞いの表は `BehaviorDelegates.of(Deps)`（`DelegateMap` を返す）。
- でき上がって、先方で確かめたら、結果が来る。

## 18. 先方の雛形の Java の層が、組み直しの形に合った（2026-12-21、セッションの間の知らせ）

先方の手元のコミット `22c02aa`（`../robustive-d`。push していない）。組み直しの版の jar と合わせて、コンパイルして流し、**ライブラリの型で、合わない所は無かった**、とのこと。

- 先方のメインが流したもの: 見本（`examples/app-java/java`。生成物、手書きの振る舞い 3 つ、試験）が、`javac -Xlint:all` で誤りと警告 0。JUnit の試験 7 件が通過。道具の試験 758 件、lint、型の検査が通過。
- 先方のサブエージェントが流したと報告し、先方のメインは流していないもの: 骨組みのまま（入口から `NotImplementedYet`）、`actorType` を書いた設定、同じ名前のユースケースが 2 つのドメインにある形、権限の行き先を書いた形（`unauthorized() == true`）。
- こちらが確かめたこと: コミット `22c02aa` と、生成物（`R.java`、`BorrowBookDelegate.java`、`BehaviorDelegates.java`）、手書き（`BorrowBookBehavior.java`）が、実物としてあること。`BehaviorDelegates.of(Deps)` が、`DelegateMap.builder().put(R.Lending.BorrowBook.FACTORY, () -> new BorrowBookDelegate(actor -> new BorrowBookBehavior(deps…, actor)))…build()` の形であること（読んだ）。先方の試験は、流していない。
- こちらの手本と違う所（生成物の中の形）: 入口のメソッドの引数は、読み手（`入口の値_<シーン>`）。`next` は、枝ごとに `of(actor)` を呼び、部品をアクセサで渡す。`withStatus` は `public static` で `(Goals goal, long statusCode)`。
- **まだのもの（先方）**: コースをまたいだ同じ名前のシーン（D-37）は、道具のほかの所（図、check、TypeScript の雛形、`@next` のコース）が扱えるようになるまで、言語をまたぐユースケースでは、誤りで止める（生成物の形そのものは、コースで分かれている）。push と公開は、先方のユーザーに伺ってから。

## 19. こちらの手本を、雛形が実際に出す形に揃えた（2026-12-21。ユーザーの指示。16 節の手本は、置き換わった）

組み直しの版の `f16b4e2`。形の正は、先方の `examples/app-java/java`（`22c02aa`）と、`docs/specifications/scaffold-java.md` の 6 節。本体（`src/main`）は、直していない。根 225 件、見本 21 件、失敗 0、飛ばし 0（メインが流した）。

- 揃えた所: 入口の読み手（`入口の値_<シーン>`）、`next` の枝ごとの `of(actor)` とアクセサ、`<Usecase>Delegate` の `public static` の `just`／`withDirective`／`withStatus`、ユースケースごとの `<Usecase>Authorizer::canAuthorize`、`BehaviorDelegates.of(Deps)`、骨組みの形、`of(actor)` の書き方、javadoc の文、アクターの種別の enum（`ActorKind`、小文字の定数）、`responseWith` の数の型（`long`）。
- 揃えていない所: パッケージの分け方（先方は、domain／application の 2 つのモジュール）、見本の名前。試験の計器（`CountdownBehavior`）は、`ScenarioDelegate` をじかに実装したまま（`BehaviorDelegates` に載らない）。骨組みの `import static …just;` は、こちらの整形（Spotless）が、使っていない import として消す。
- 同じ名前のシーン（`Relay…`）: 先方の道具は、今は作らない。同じ決まりを当てて、手で書いた。読み手の `Endpoints.Basics.入口の値_<シーン>` と `Endpoints.Alternatives.入口の値_<シーン>` は、ぶつからずにコンパイルが通った（手書きの側は、2 つめを、入れ物つきの名前で書く）。
- 気づいた所: 雛形の権限の表には、basics と alternatives しか書けないので、goals のシーンから始める `Usecase` は、表では許せない（こちらの試験は、だれでも通す表を `UsecaseFactory.of` に渡して作る形にした）。
- 確かめていない: 雛形が出したものそのものを、こちらでコンパイルして流すこと。壊して落ちることは、サブエージェントが 4 通り確かめた（メインは、流し直していない）。

## 20. 先方の決定: 入口の責務は、来た値の形のチェックだけ（2026-12-21、セッションの間の知らせ。先方のユーザーの決定）

先方の規約（`rules/java.md` の決まり 9）と見本（先方の手元の `136ad3d`。push していない）。Inspector の決定 838 の形。

- 入口（`endpoints` のメソッド。`validateEntry` が呼ぶ）は、型、長さ、id の形など、送られた値だけで決まることを見て、通れば、同じ名前のシーンを作って進む。**アクターを見ない。名義をシーンに足さない。データを引かない。副作用を書かない。**
- 入口がゴールを返すのは、形が悪いときだけ。権限で断られたときの行き先は、`unauthorized` の欄。
- 名義と権限は、同じ名前のシーンの本体が、アクターから取り、データを引いて確かめる。外から受けるシーンは、来た値だけを持つ。
- 前の「名義は、入口がアクターから足す」は、この決定で改まった。

**こちらへの影響**:

- ライブラリの型と動きに、頼むものは無い（先方の見立て）。`validateEntry` にアクターが渡ること（D-27）、入口が終わりのシーンを返したら、権限を確かめずに終えることは、そのまま。雛形の `<Usecase>Delegate` は、`validateEntry` でも `of(actor)` を呼ぶので、アクターは要る。
- SPEC の D-27 の理由の 1 つ（名義を、入口がアクターから足す）は、雛形の規約では、使わなくなった。
- こちらの手本（`ListConversations` の入口が、アクターから名義を足し、サインインしていない人に 401 のゴールを返す）は、先方の規約と合わなくなった。合わせた結果は、次の節に書く。

## 21. 20 節の規約に、こちらの手本を合わせた結果（2026-12-21）

組み直しの版の `49af740`。本体（`src/main`）は、直していない。根 225 件、見本 22 件、失敗 0、飛ばし 0（メインが流した）。

- `ListConversations` の入口のあるシーンから、`accountId` を外した（項目なし）。入口は、同じ名前のシーンを作るだけ。シーンの本体が、アクターから名義を取って、一覧を引く。
- サインインしていない人は、権限の表が断り、`unauthorized.basics.<シーン>()` が、アクターを見て、401（サインインを求めるゴール）か、403（エラー画面のゴール）を返す。**401 にも、権限で断った印（`unauthorized() == true`）が付くようになった**（前は、入口が返していたので、付かなかった）。並びは `[取得する(), ゴール]`。
- 「入口が、終わりのシーンを返したら、権限を確かめずに終える」の試験は、`Relay` の入口が、整数でない値に、400 を添えたゴールを返す形で、残した。
- 試験の見本（`src/test` の `sample`）の `unauthorized` は、書いていないまま（`NotAuthorized` で失敗することを確かめる試験を、保つため）。401／403 の行き先は、利用側の見本（`examples/consumer`）だけ。

**気づいた所（知らせ）**:

1. 項目の無いバックエンドのシーン（`<シーン>()`）で、雛形が `of(actor).basics.<シーン>()` を出すことは、先方の作り方（`javaWrite.ts`）から読んだだけ。先方の見本に、項目の無いバックエンドのシーンが無いので、実物では確かめていない。
2. 見本の `unauthorized` の行き先が、サインインのゴールを返す。定義に、そのシーンからサインインのゴールへの線（`@next`）が要るかもしれない（骨組みの注釈の候補は、定義の線から出るため）。こちらに定義は無いので、骨組みの注釈には足していない。

## 22. 21 節の気づきへの、先方の返事（2026-12-21、セッションの間の知らせ）

1. **項目の無いバックエンドのシーン**: 先方が、実物で確かめた（事実）。入口のシーンを項目なしにして scaffold を流すと、`record <シーン>() implements Basics {}`、口は `<シーン>()`、`Delegate` の interface は `Context<…> <シーン>() throws Exception;`。組み直しの jar と合わせて、`javac -Xlint:all` の誤りと警告 0、試験の骨組み 3 件が通過。こちらの手本の形と、同じ。
2. **`unauthorized` の行き先を、2 つのゴールに返し分ける形**: 骨組みの注釈の候補は、定義の、そのシーンからゴールへの線（`@next`）から出る。道具の check は、コードが、定義に無い次のシーンへ進むと、誤りにする（`unauthorized` のメソッドも、そのシーンの処理として読む）。返し分けるなら、定義に、両方のゴールへの `@next` が要る（事実）。
3. 先方が読んだこと: prototype-boilerplate の規約は、「ゴールで終えるのは、だれでもない人が断られたときだけ。ほかの種別の取り違えは、ゴールにしない（reject。403）」。Java の雛形の規約には、まだ書いていない（書くかは、先方がユーザーに伺う）。**こちらの利用側の見本は、ゲストにも、403 を添えたゴールを返している**（その規約とは、違う。決まったら、合わせるかを考える）。

## 23. 頼み: Application 層のパッケージの名前を、`application` から `implementation` に（2026-12-22。こちらのユーザーの決定。SPEC D-50）

こちらの利用側の見本（`examples/consumer`）を、Robustive-ts の利用側（prototype-boilerplate の `src`）と同じ 4 つの層のパッケージに分けると決めた: `domain`、`dependencies`、`implementation`、`presentation`。

- **頼み**: 雛形の出す Application 層のパッケージを、`<basePackage>.application.behaviors` から `<basePackage>.implementation.behaviors` に変えてほしい（`BehaviorDelegates`、`<Usecase>Delegate`、手で書く `<Usecase>Behavior` と、その試験）。モジュールのフォルダ（`java/application`）の名前をどうするかは、そちらで決めてほしい。
- 理由（こちらのユーザーの言葉の要旨）: `application` だと、並びで `domain` より上に出て、層の上下と合わない。TS の側は `src/implementation`。
- `domain` の側（`domain.actors`、`domain.models`、`domain.usecases.<ドメイン>`）は、今の実物と同じ。変える頼みは無い。
- こちらの見本は、先に `example.implementation.behaviors.<ドメイン>` に組み替える（`feature/restructure`）。そちらが変えるまで、Application 層の名前だけ、見本と実物が違う。
- ライブラリの本体（型とシグネチャ）は、変えない。jar は、この組み替えでは置き換わらない（見本だけを直す）。
- 見本のうち、雛形が作らない所: `domain.repositories`（手書きの interface）、`dependencies`（その実装）、`presentation`（`Service`、`Main`）。
- 2026-12-22: この頼みは、ユーザーが、先方に直に知らせた（こちらのセッションからは、送っていない）。

## 24. 先方の知らせ: 手書きの振る舞いの形が変わった（2026-12-22、セッションの間の知らせ。依頼ではない。先方の `096b2a9`）

こちらは、先方の実物（`../robustive-d/examples/app-java/java/`）を読んで確かめた（読んだだけ。コンパイルも、流してもいない）。

1. **手書きの `<Usecase>Behavior` のフィールドは 3 つ**（先方の決定 042）: `endpoints = new Endpoints() {…}`、`unauthorized = new Unauthorized() {}`、`scenes = new Scenes() {…}`。前の `basics`／`alternatives`（コースごと）と、`Endpoints.Basics`、`Unauthorized.Basics` の入れ子は、無くなった。シーンを作る式は、コースつきのまま（`new BorrowBook.Basics.X(…)`）。
   - 先方の理由: シーンの名前は、シナリオの全体で 1 つだけ、と決まった（同じ名前を 2 つのコースに置けば、定義の誤り）。**こちらの D-37（同じ名前のシーンを、コースをまたいで置ける）は、雛形の作るコードでは、使われなくなる。ライブラリの動きは、変えていない。**
2. **権限の行き先**（先方の規約の決まり 11）: サインインを求めるゴール（401）を返すのは、nobody だけ。ほかのアクターは 403（`unauthorized` は null を返す）。こちらの利用側の見本は、ゲストにも、403 を添えたゴールを返している（違う）。
3. **証拠の型**（先方の決定 044）: 道具が、証拠の型ごとに sealed な interface を作り、実装と作る関数は、手書きの 1 クラス。作る関数は `io.github.robustive.Actor` を受ける。ライブラリに要るものは、無い、とのこと。
4. **Application 層のパッケージは `<basePackage>.implementation.behaviors`、モジュールは `java/implementation` になっていた**（23 節の頼みと、同じ形。実物で確かめた）。

## 25. 頼み: `<Usecase>Delegate` が振る舞いを探す switch を、シーンの名前だけに（2026-12-22。こちらのユーザーの決定。SPEC D-52）

- **ライブラリのシグネチャは、変えない。** `validateEntry(actor, course, sceneName, raw)`、`authorize(actor, domain, usecase, course, sceneName)`、`unauthorized(actor, course, sceneName)`、`Authorizer#canAuthorize(actor, course, sceneName)`、`usecaseFrom(domain, usecase, course, sceneName, raw)` は、コースを受けたまま。
- **頼み**: 雛形の作る `<Usecase>Delegate` の、`validateEntry` と `unauthorized` の中の switch を、`switch (course + "/" + sceneName) { case "basics/<シーン>" -> … }` から、`switch (sceneName) { case "<シーン>" -> … }` に変えてほしい。理由: シーンの名前は、シナリオの全体で 1 つ（そちらの決定 042）なので、振る舞いを探すのは、名前だけで足りる。
- 権限の表（`<Usecase>Authorizer`）の switch は、今のまま（コースと名前の組）。ユーザーの決定（2026-12-22）。変える頼みは、無い。
- こちらの手本（`examples/consumer` と、試験の見本）は、先に、この形に組み替える（`main`）。そちらが変えるまで、switch の形だけ、手本と実物が違う。
- 合わせて知らせ: 権限なしの失敗 `FailureReason.NotAuthorized` の HTTP の番号を、こちらの見本の `Service` と、本体の javadoc の表で、401 から 403 に直した（そちらの規約の決まり 11 と同じ）。本体の javadoc の古い例も直した（注釈だけ。型とシグネチャは同じ）。**組み直しの版は、`main` に入った。新しい jar は `main` の作業ツリー（`robustive-java/build/libs/`）の側**（`../robustive-java-restructure/build/libs/` のものは、置き換えていない。本体のコードは同じで、javadoc だけが古い）。
- 2026-12-22: この節を、ユーザーの承認を得て、セッションの間の知らせで先方に送った（先方の受け箱に届いた、まで。読まれたかは、確かめていない）。

## 26. 25 節の頼みを、改める: switch は、`course + "." + sceneName`（2026-12-22。こちらのユーザーの決定。SPEC D-52 を改めた）

**25 節の「シーンの名前だけに」は、取り下げる。** ユーザーが、読みやすさのために、コースを残す、と改めた。

- **頼み**: 雛形の作るコードの switch を、`switch (course + "/" + sceneName) { case "basics/<シーン>" -> … }` から、**`switch (course + "." + sceneName) { case "basics.<シーン>" -> … }`** に変えてほしい（つなぐ字を、斜線から、点に）。
- 当たるのは 2 か所: `<Usecase>Delegate` の `validateEntry` と `unauthorized` の中の switch、権限の表（`<Usecase>Authorizer#canAuthorize`）の switch。
- ライブラリのシグネチャは、変えない（25 節と同じ）。動きも、今の実物（斜線）と同じ（コースだけ違う入口は、無いシーン）。
- こちらの手本は、先に、この形に組み替える（`main`）。
- 2026-12-22: 先方の返事（セッションの間の知らせ）。この頼みは、先方のユーザーの同じ決定で、もう入った（先方の手元の `main` の `2c93e45`。push は、まだ）。変えたのは、`<Usecase>Delegate` の `validateEntry` と `unauthorized`、権限の表の、3 つの switch。動きは前と同じ。25 節の「名前だけに」は、直し始めていなかった。先方の見本の Java は、`../robustive-java-restructure` の jar でコンパイルし、試験 11 件が通った、とのこと（先方が流した）。jar の切り替えは、先方がユーザーに伺ってから。こちらは、実物に点の形の switch があることを、読んで確かめた。
