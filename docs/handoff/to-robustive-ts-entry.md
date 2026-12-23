# 指示書: 外からの入口（生の値で始める仕組み）を、Robustive-ts に入れる

最終更新: 2026-12-23（頭の注記の版を、公開の版 1.3.0 に直した）

> **済み。** Robustive-ts は、1.3.0（返事の時点では 2.0.0 と呼ばれていた）に `Robustive#usecaseFrom` の 1 つだけを入れた（返事: `../robustive-ts/docs/handoff/usecase-from.md`）。Java の側は、呼ぶ口を同じ形に合わせた（SPEC の D-13）。下は、出した時点の頼みの記録。口の名前と形は、今のものと違う。

- 宛先: Robustive-ts（`@robustive/robustive-ts`。`Robustive/Robustive-ts`）のリポジトリで作業するエージェント
- 出した所: robustive-java のセッション（Java 版の流れと名前を、Robustive-ts に揃える設計の途中で出た話）
- 読んだ Robustive-ts のコード: 1.2.0（`c013a03`）の `src/usecase.ts`、`src/actor.ts`、`README.md`、`docs/SPEC.md` の見出し。道と行は、その時点のもの。始める前に、今のコードで確かめ直す
- 進め方: Robustive-ts の `CLAUDE.md` に従う（仕様が先、実装は後。SPEC に無い判断は、ユーザーに確かめる）。この文書は、頼むことと、仕様の案。**4 節の「決める点」を、ユーザーに確かめてから、SPEC に書き、実装に入る。** 3 節は案であり、決定ではない

## 1. 頼むこと

**外から来た、まだ確かめていない値で、ユースケースを始める口（以下、入口）を、Robustive-ts に入れる。** 今は、利用側（prototype-boilerplate、Inspector、robustive-java-poc の TypeScript の側）が、それぞれの委譲（`BackendScenarioDelegate`）の中に、同じ仕組みを書いている。Java 版（robustive-java）は、これをライブラリが持つ。2 つの言語で、同じ仕組みにしたい。

ユーザーの考え（2026-12-15）: 「Robustive-ts でも、同様の仕組みを加えたほうが良い」。

## 2. 背景

### 2.1 今の形（読んで確かめたこと）

Robustive-ts 1.2.0 には、入口という考えが無い。`R.<domain>.<usecase>.<course>.<scene>(値)` で作ったユースケースは、そのシーンを最初のコンテキストにして、`interactedBy` で流れる。値は、型の上では、シーンの値の型。

利用側は、HTTP の入口で、本文（`unknown`）を、そのまま値として渡している。

```ts
// robustive-java-poc の src/implementation/backend/usecaseApi/usecaseApiHandler.ts（prototype-boilerplate と同じ形）
const usecase = factory[route.scene](associatedValues, id)        // 本文を、そのまま、シーンの値として渡す
usecase.set(new BackendScenarioDelegate(choreography, { entry: true, log: options.log }))
return usecase.interactedBy(actor)
```

そして、委譲が、最初の 1 歩だけを、入口の関数（behavior の `endpoints` の、同じ名前の関数）に振り向けている。

```ts
// 同 backendScenarioDelegate.ts の next（要点）
if (!this.entryPending) return super.next(to, actor, scenario)
this.entryPending = false
if (!behavior.endpoints || to.course === "goals") return notFound()
const { scene, course: __c, directive: __d, ...raw } = to as Record<string, unknown>
const endpoint = hasOwn(behavior.endpoints, scene) ? behavior.endpoints[scene] : undefined
if (typeof endpoint !== "function") return notFound()
return endpoint(raw)                                              // 確かめていない値を、入口の関数へ
```

### 2.2 この形の、弱い所

1. **型が、嘘をつく。** 最初のコンテキストは、型の上では「確かめた、シーンの値」だが、中身は、確かめていない本文。`performedScenario` の 1 つめにも、そのまま残る。
2. **「入口から始めた」という事実を、ライブラリが知らない。** 委譲が、旗（`entryPending`）で覚えている。完了のログで、最初の 1 歩を `endpoints.名前` と出すのも、委譲が自分で覚えて行っている。
3. **同じ仕組みを、利用側ごとに書いている。** 入口の無い名前を「見つからない」にする決まり、goals のコースを断る決まり、`Object.prototype` の名前を踏まないための確かめを、それぞれが持つ。
4. **途中のシーンを、外から直に呼べる穴**（2026-11-17 の提案 `robustive-ts-entry-scenes-proposal.md`。ユーザーの手元の、ワークスペースの根にある）を塞いでいるのは、利用側の、この仕組み（入口の関数があるシーンだけを、外から始められる）。ライブラリの決まりには、なっていない。

### 2.3 Java 版の形（手本）

robustive-java の `docs/specifications/robustive-flow.md`（2.2〜2.4 節、2.8 節）。要点:

```java
// 委譲（ScenarioDelegate）に、入口の口がある。既定は、どの名前も「見つからない」
default Context<S, D> entry(String course, String sceneName, RawValues raw, Actor actor, Scenario<S, D> scenario) throws Exception;

// 名前と、生の値から、ユースケースを作る（HTTP の層が使う）
Usecase<?, ?> usecase = R.scenarioFrom(domain, usecaseName).orElseThrow(...).usecaseFrom(course, sceneName, raw);
InteractResult<?, ?> result = usecase.interactedBy(actor);
```

- 入口から始めたユースケースは、最初の 1 歩で、`next` ではなく `entry` を呼ぶ。2 歩目からは、ふつうに進む。
- 入口の無い名前は、決まった失敗（見つからない）になる。HTTP の層は、それを 404 にするだけ。
- 生の値は、型の付いたシーンにならない（`RawValues` という、確かめていない値の型のまま、入口の関数に届く）。

## 3. 仕様の案

### 3.1 守ること（案の芯。変えるなら、理由をユーザーに伝える）

1. **足すだけ。** 今ある呼び方（`R.…<scene>(値)`、`set`、`interactedBy`、`progress`）の動きと型を、変えない。入口を使わない利用側は、何も直さなくてよい。
2. **確かめていない値は、`unknown` のまま、入口の関数に届く。** シーンの値の型に、化けさせない。最初のコンテキストにも、入れない。
3. **入口から始めたことを、ライブラリが知っている。** 委譲が、旗で覚えなくてよい。
4. **入口の無い名前、goals のコース、知らない名前は、同じ 1 つの誤りで断る**（存在を隠す。利用側が 404 にできる）。名前の確かめは、今の `assertScene` と同じく、`Object.prototype` の名前を踏まない形で行う（`docs/TASK-TREE.md` の T-12 の覚え書きを見る）。
5. **既定は、何も開かない。** 委譲が入口を持たないユースケースは、外から始められない。
6. **Java 版と、言葉を揃える**（`entry`、最初の 1 歩、見つからない）。食い違う所は、一覧にして、ユーザーに確かめる。

### 3.2 委譲の口（案）

```ts
export interface IScenarioDelegate<Z extends Scenes, Directive = null> {
    next?(to, actor, scenario): Promise<Context<Z, Directive>>;
    authorize?(actor, domain, usecase): boolean;
    complete?(withResult): void;
    /** 入口。外から来た、まだ確かめていない値を受けて、形と権限を確かめ、確かめた値で目的のシーンへ進むか、ゴールを返す */
    entry?<A extends IActor<NOCARE>, S extends Scenario<Z, Directive>>(
        course: Courses, scene: string, raw: unknown, actor: A, scenario: S
    ): Promise<Context<Z, Directive>>;
}
```

`Scenario` にも、`next` と同じ形で、`entry(course, scene, raw, actor)` を置く（委譲があれば委譲へ。無ければ、見つからない、の誤りで reject）。

### 3.3 始め方（案）

```ts
// 名前と、生の値から作る。コースとシーンの名前は、外から来た文字のまま渡せる
const usecase = R.messaging.listConversations.usecaseFrom(course, scene, raw, id?);
usecase.set(delegate);
const result = await usecase.interactedBy(actor);
```

- 返すのは、今と同じ `Usecase`。違いは、最初の 1 歩が `scenario.entry(...)` になること。
- ドメインとユースケースの名前も、外から来る。今は、利用側が `R[domain]` を、型を外して引いている。名前から引く口（例: `R.scenarioFrom(domain, usecase)`。無ければ `undefined`）を足すかは、決める点。
- `usecase.course` と `usecase.scene` は、外から来た名前のまま持つ（確かめる前なので、型は `string`）。入口から始めたことが分かる印（例: `usecase.startsFromEntry`）を持つ。

### 3.4 `interactedBy` と `progress`（案）

- 入口から始めたとき: 権限を確かめたあと、最初の 1 歩で `scenario.entry(course, scene, raw, actor)` を呼び、返ったコンテキストを、`performedScenario` の 1 つめにする。それが、goals か、指示のあるコンテキストなら、そこで止まる。そうでなければ、今までどおり `next` で進む。
- シーンから始めたとき: 今のまま。
- `progress`: 入口から始めたユースケースの 1 歩目は、`entry`。

### 3.5 結果（案）

- `InteractResult` に、入口から始めたことを載せる（例: `entry?: { course: string; scene: string }`。生の値は、載せない）。利用側の完了のログは、これを読んで、最初の 1 歩を `endpoints.名前` と出せる。
- 入口が断ったとき（見つからない）の `failedSceneContext` は、まだコンテキストが無い。今の型は、必ずあるものとしているので、形を決める（決める点）。

### 3.6 誤り（案）

今ある `UnknownScene`（定義に無いシーン）に並べて、入口の無いシーンの誤りを、ライブラリが持つ（例: `UnknownEntry`。文に、`ドメイン.ユースケース.endpoints.コース.シーン` の形の場所を入れる）。利用側は、今、自分の `SystemError`（`SystemErrorCode.sceneNotFound`）で表している。

## 4. 決める点（ユーザーに確かめる。依存の深い順）

1. **入れるか、入れる範囲**: 3 節の全部か、委譲の口（3.2）と始め方（3.3）だけか。
2. **言葉**: `entry` か、利用側の今の言葉 `endpoints` か。Java 版は `entry`（メソッド）と、場所の文字の `endpoints`（`ドメイン.ユースケース.endpoints.コース.シーン`）を、両方使っている。揃え方を決める。
3. **始め方の形**: `R.<domain>.<usecase>.usecaseFrom(course, scene, raw, id?)` でよいか。名前から引く口（`R.scenarioFrom`）を足すか。
4. **入口の関数の置き場**: 委譲の `entry` 1 つ（中で、名前で振り分けるのは、利用側）か、シーンの名前ごとの表（今の利用側の `endpoints` の形）を、ライブラリが型で持つか。後者は、「入口のあるシーン」が型に出るので、2026-11-17 の提案の、案 A（入口の宣言）と案 B（渡せるシーンを、型で入口に限る）に、つながる。
5. **結果の形**: 3.5 の `entry` の載せ方。入口が断ったときの `failedSceneContext`。
6. **誤りの型**: 3.6。`UnknownScene` と分けるか、1 つにするか。
7. **版**: 足すだけなら、1.3.0 か。
8. **2026-11-17 の提案との関係**: この入口の仕組みを、あの提案の、案 A の実現として扱うか、別のものとして並べるか。

## 5. 作るもの

- SPEC の節（決定の番号つき。却下した案: 利用側が持ち続ける、最初のコンテキストに生の値を入れ続ける）と、TASK-TREE のタスク。
- `src/usecase.ts`（委譲の口、`Scenario#entry`、始め方、`interactedBy`、`progress`、結果、誤り）、`src/index.ts`（公開）。
- README（入口の書き方、HTTP の層の手本、「途中のシーンを、外から直に呼ばせない」の決まり）。
- 利用側への知らせ（prototype-boilerplate、Inspector）: `BackendScenarioDelegate` の `entryPending` の仕組みを、ライブラリの `entry` に置き換える手順。**利用側のリポジトリは、このタスクでは直さない**（頼む文書を出すだけ）。

### 試験（少なくとも）

- 入口から始めると、最初の 1 歩で `entry` が呼ばれ、`next` は呼ばれない。2 歩目からは `next`。生の値が、そのまま（`unknown`）届く。
- 入口が、goals か、指示のあるコンテキストを返すと、そこで止まる。
- 委譲に `entry` が無い、知らないコース、知らないシーン、goals のコース、`Object.prototype` の名前（`constructor`、`toString`、`__proto__`）は、どれも、同じ誤りで断る。**振る舞いは、1 つも呼ばれない。**
- 権限が無いと、`entry` は呼ばれない。
- 結果に、入口から始めたことが載る。生の値は、載らない。`complete` が、ちょうど 1 回呼ばれる（**「呼ばれない」だけを見ない。回数を見る**）。
- 型の試験: 入口の関数の `raw` は `unknown`。シーンの値の型として、読めない。
- シーンから始める、今ある試験が、全部通る（今ある動きは、変わらない）。
- 書いた試験は、守りたい性質を壊して、落ちることを確かめる（少なくとも 2 通り）。

## 6. robustive-java との約束

- 決まったら、Robustive-ts の側から、robustive-java 向けの返事を出してほしい（置き場は、そちらで決める）: 決まった名前と形（実物のコードの例）、SPEC の決定の番号、版。
- Java 版と、形や言葉が食い違う所があれば、決める前に、知らせてほしい。Java 版は、まだ公開していない（`0.1.0` の前）ので、合わせて直せる。
- Java 版が、Robustive-ts と変えている所（同期、権限が無いときに失敗の結果を返す、回数の上限）は、robustive-java の `docs/specifications/robustive-flow.md` の 5 節。**これらを、Robustive-ts に入れることは、この指示書では頼まない。**

## 7. この指示書の範囲の外

- prototype-boilerplate、Inspector、robustive-java-poc を、直すこと。
- 2026-11-17 の提案の、案 C（前のシーンが確かめた値を、型で区別する）。
- 読むだけの入口を GET で呼ぶ話（robustive-harness-ts の指示書 `prototype-boilerplate-get-entries.md`。ユーザーの手元では `robustive-d/docs/handoff/` にある）。入口の定義の書き方が、そちらでも決まるので、4 節の 4 を決めるときに、合わせて読む。

## 8. 確かめていないこと

- 3 節の案が、Robustive-ts の今の型の作り（`Proxy` と、型のキャスト。SPEC の D-1、D-17）に、収まるか。
- Inspector と prototype-boilerplate の `BackendScenarioDelegate` が、robustive-java-poc のものと、同じ形か（読んだのは、robustive-java-poc の写しだけ）。
- `progress` を、入口から使っている利用側が、あるか。
