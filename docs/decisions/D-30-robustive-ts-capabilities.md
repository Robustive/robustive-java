# D-30: Robustive-ts でできることの一覧と、Java の案との突き合わせ

最終更新: 2026-12-23（Robustive-ts 1.5.0 が npm に公開された、と書き改めた）

- もとの決定: `docs/SPEC.md` の D-30（Robustive-ts でできることを実現し、形は、Java で単純にできる所は単純にする）。未決 12、13、14。
- 正は SPEC。この文書は、決めるための材料。**ここに書いた案は、決定ではない。**

## 読んだもの

- Robustive-ts: ブランチ `feature/authorizations`（`dc1dd81`。決めた時点では、1.5.0 は npm に出ていなかった。2026-12-23 に npm に公開された。タグ `v1.5.0`、master の `47c1495`）の `src/usecase.ts`、`src/actor.ts`、`src/enum.ts`、`src/index.ts`。
- 使われ方: prototype-boilerplate（ブランチ `robustive-ts-1.5`）の `src`、inspector。機能ごとに、その語を含むファイルの数を数えた（下の「使われ方」の列）。**inspector の数は、作業ツリーの写しを含むらしく、大きく出ている。有る・無いだけを読む。**
- Java: ブランチ `feature/authorization` の `src/main`。

## 一覧

「案」は、未決 14 の組み直しの案（`R` のインスタンス、`Requirements`、コースの型、`register` を無くし、ユースケースごとの 1 ファイルに、シーンの型と、static な口と、定数を置く）。

### A. ユースケースを定義する

| # | Robustive-ts でできること | 使われ方 | 今の Java | 案 |
| --- | --- | --- | --- | --- |
| A1 | シーンを、コース（basics／alternatives／goals）ごとに、値の型つきで定義する（`static scenes`） | 全部のユースケース | できる（sealed interface と record。生成物） | できる（同じ） |
| A2 | 値の無いシーン（`empty`）と、値つきのシーン（`withValues<…>()`） | 全部 | できる（部品の無い record） | できる |
| A3 | コースが違えば、同じ名前のシーンを置ける | 未確認 | **できない**（record が、ユースケースの型に平らに並ぶ） | できる（未決 13。コースの中に入れ子） |
| A4 | 指示（Directive）の型を、ユースケースごとに決める | pb は、全部同じ型（`ResponseDirective`） | できる（`Usecase<S, D>` の `D`） | できる |
| A5 | 権限の表（`static authorizations`: 種別 → コース → 始められるシーン）を、ユースケースごとに持つ。無いと、型の検査で止まる | 全部 | できる（表は生成物。関数 `Authorizer` を登録。D-22） | できる（定数に束ねる） |
| A6 | 定義の食い違い（`static scenes` と型、表に無いシーンの名前、予約のドメイン名）を、型の検査で止める | — | 生成物なので、道具の側で止める | 同じ |

### B. 流すものを作る

| # | Robustive-ts でできること | 使われ方 | 今の Java | 案 |
| --- | --- | --- | --- | --- |
| B1 | `R.ドメイン.ユースケース.コース.シーン(値)` で、補完しながら、流すもの（`Usecase`）を作る | pb、inspector | できる（`R` のインスタンスのフィールド） | できる（`ユースケース.コース.シーン(値)`。型の名前をたどる。`R` のインスタンスは要らない） |
| B2 | 実行の id を決める（`usecaseFrom` の引数。無ければ、自動） | pb（要求の id） | できる（`withId`） | できる |
| B3 | 外から来た名前（ドメイン、ユースケース、コース、シーン）と値から、作る（`R.usecaseFrom`）。名前が無い、入口でないシーン → `undefined` | pb 2、inspector | できる（生成物の `R#usecaseFrom`。値は、`validateEntry` が確かめる） | できる（定数の一覧から引く） |
| B4 | `usecaseFrom` に、振る舞いの作り方を渡す（`DelegateProvider`。型が合っているかを、検査する） | pb | できる（`R.Delegates`。record なので、入れ忘れると、コンパイルが止まる） | **形を選ぶ**: 置き場を、ライブラリの型（鍵は定数）にすると、入れ忘れは、起動のときの検査になる。生成物の record を残せば、コンパイルで止まる |
| B5 | ドメインとユースケースの名前の一覧（`R.keys`） | inspector | できる（`domains()`、`usecasesOf()`） | できる（定数の一覧） |
| B6 | シーンの名前を、定数として引く（`scenario.keys.basics.シーン名`、`U.keys…`。`switch` の `case` や、試験の名前に使う） | pb 22、inspector | 要らない（`switch` は、型のパターン。名前は `Scenes.nameOf`） | 同じ |
| B7 | `Scenario` が、どのユースケースのものかを見分ける（`R.typeGuards`） | pb 0、inspector 0 | 無い（要らない。型が付いている） | 同じ |

### C. 振る舞いを書く、渡す

| # | Robustive-ts でできること | 使われ方 | 今の Java | 案 |
| --- | --- | --- | --- | --- |
| C1 | 振る舞いを、委譲（`IScenarioDelegate`）に書き、`usecase.set(delegate)` で渡す | pb 4、inspector | できる（`ScenarioDelegate`、`Usecase#set`） | できる |
| C2 | 振る舞いを、`Scenario` を継いだクラスに書く（`next` を上書き） | **pb 0**（`Scenario` を継いだクラスは、`static scenes` と `static authorizations` を持つだけ。`next` を上書きしている所は、無い） | できる（`Requirements`、`ScenarioFactory`） | **無くなる**。渡し方は、C1 だけ |
| C3 | 次のシーンを返す（`scenario.just(…)`）、指示を添えて止める（`scenario.withDirective(…)`） | pb 17、inspector | できる（`Context.just`、`Context.withDirective`） | できる |
| C4 | 次のシーンを、補完しながら作る（`scenario.basics.シーン(値)`） | 全部 | できる（`new ユースケース.シーン(値)`） | できる（`new ユースケース.コース.シーン(値)`） |
| C5 | 委譲を包む（`ScenarioDelegateWrapper`） | pb 0、inspector 0 | できる | できる |
| C6 | 終わったときに、結果を受ける（`complete`。成功でも、失敗でも） | pb、inspector | できる。権限で断ったときも、呼ぶ（ここは、変えている） | できる |

### D. 流す

| # | Robustive-ts でできること | 使われ方 | 今の Java | 案 |
| --- | --- | --- | --- | --- |
| D1 | アクターを渡して、ゴールか、指示まで流す（`interactedBy(actor)`） | 全部 | できる | できる |
| D2 | 流れを、文脈で包む（`interactedBy(actor, recursiveWrapper)`。トランザクションなど） | inspector（多数）、pb 0 | **無い** | 足す（未決 12） |
| D3 | 1 歩だけ進める（`usecase.progress(actor)`）、今のコンテキストを読む（`currentContext`） | `progress`: pb 0、inspector 0。`currentContext`: 試験の支えに 1 か所ずつ | **無い** | **無い**（足すかは、決めていない） |
| D4 | 非同期（Promise） | 全部 | 同期。仮想スレッドで流す `interactedByAsync` がある | 同じ |
| D5 | 結果（成功／失敗、通ったシーンの並び、最後のコンテキスト、始めと終わりの時刻、かかった時間、id、アクター、ドメイン、ユースケース） | 全部 | できる（`InteractResult`。失敗の理由は、`FailureReason` で種類に分ける） | できる |
| D6 | 振る舞いを呼ぶ回数の上限 | 無い | ある（Java だけ） | ある（置き場を決める） |

### E. 権限

| # | Robustive-ts でできること | 使われ方 | 今の Java | 案 |
| --- | --- | --- | --- | --- |
| E1 | アクターの種別（`kind`） | 全部 | できる（`Enum<?> kind()`。D-28） | できる |
| E2 | 表で、始められるかを確かめる（始めのシーンだけ） | 全部 | できる（`Authorizer`） | できる |
| E3 | 委譲の `authorize` で、さらに絞る（AND） | pb、inspector | できる | できる |
| E4 | 断ったときの行き先（`unauthorized`。ゴールを返すと、成功に印） | pb 20、inspector | できる | できる |
| E5 | 行き先が無いときは、投げる（`ActorNotAuthorizedToInteractIn`） | — | 失敗の結果を返す（ここは、変えている） | 同じ |
| E6 | ページを見てよいか（`IActor#canAccessPage`。任意） | inspector、pb 0 | **無い** | **無い**（フロントの画面の話。足すかは、決めていない） |
| E7 | アクターが、利用者を持つ（`IActor#user`、`AbstractActor`） | 全部 | 無い（プロダクトのアクターの型が、自分で持つ） | 同じ |

### F. ほか

| # | Robustive-ts でできること | 使われ方 | 今の Java | 案 |
| --- | --- | --- | --- | --- |
| F1 | 値つきの enum（`SwiftEnum`） | pb 2、inspector | 要らない（sealed interface と record が、言語にある） | 同じ |
| F2 | 型の道具（`InferScenes`、`ContextOf`、`AllUsecases` など） | pb | 要らない（型の計算が無い。生成物が、型を名指しする） | 同じ |

## 漏れと、決めること

**今の Java に無く、案でも、まだ決めていないもの**

| # | 中身 | 見立て |
| --- | --- | --- |
| D2 | 流れを包む引数 | inspector が、実際に使っている。足す（未決 12） |
| D3 | 1 歩だけ進める（`progress`）、今のコンテキスト（`currentContext`） | プロダクトのコードでは、使われていない。試験の支えで、`currentContext` を 1 か所。足さなくてよい見込み。**ユーザーに訊く** |
| E6 | `canAccessPage` | フロントの画面の話（inspector の `src` と `packages` で、5 ファイル）。Java のバックエンドでは、使い道が無い見込み。**ユーザーに訊く** |
| A3 | コースをまたいで、同じ名前のシーン | 未決 13 で、できるようになる |

**案で、今よりできなくなるもの**

| # | 中身 | 見立て |
| --- | --- | --- |
| C2 | 振る舞いを、`Scenario` を継いだクラスに書く | prototype-boilerplate では、使われていない（0）。inspector の `src` と `packages` では、`extends Scenario<` と書くファイルが 1 つだけ見つかり、`next` は持っていなかった（定義の書き方が違うらしく、数えきれていない）。**ユーザーに訊く** |
| B4 | 振る舞いの入れ忘れを、コンパイルで止める | 形を選べば、残せる（生成物の record）。部品が 1 つ増える |

**どちらでも、できるもの**: A1、A2、A4、A5、B1、B2、B3、B5、C1、C3、C4、C5、C6、D1、D4、D5、E1〜E5。

## 決まったこと（2026-12-20。ユーザー）

| # | 決定 | SPEC |
| --- | --- | --- |
| C2 | 落とす。振る舞いの渡し方は、`set(delegate)` だけ | D-31 |
| D3 | 足す（`progress`、`currentContext`）。形は、未決 15 | D-32 |
| E6 | 足す（`canAccessPage`）。形は、未決 16 | D-32 |
| D2 | 足す向き。形は、未決 12 | — |

## 確かめていないこと

- inspector の中の、使われ方の中身（数えただけ。`Scenario` を継いだクラスが、`next` を上書きしているかは、読んでいない）。
- 案のコード（コンパイルして流しては、いない。同じ名前の型と static なメソッドが共存できること、入れ子の型を継いでたどれることだけ、小さなコードで試した）。
- Robustive-ts 1.5.0 の、公開のあとの形（決めた時点。公開のあと、`614cbe8` からの `src` の差分は読んだ。SPEC の D-21 の「覆す条件」）。
