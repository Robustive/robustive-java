# 提案書: 委譲を包む土台のクラス `ScenarioDelegateWrapper` を、Robustive-ts にも入れる

最終更新: 2026-12-16（返事を受けた。頭に、結果を書いた）

> **済み。** Robustive-ts は、提案の 3 節の形で入れた（1.4.0 の予定。この時点では、ブランチ `feature/scenario-delegate-wrapper` の `846b5b4`。未公開）。返事の写し: [from-robustive-ts-scenario-delegate-wrapper.md](./from-robustive-ts-scenario-delegate-wrapper.md)。下は、出した時点の提案の記録。

- 宛先: Robustive-ts（`@robustive/robustive-ts`）のリポジトリで作業するエージェント
- 出した所: robustive-java のセッション（Java 版に、同じ型を足した。SPEC の D-18）
- 読んだ Robustive-ts のコード: 1.3.0（`456b2a9`）の `src/usecase.ts`、`src/index.ts`、`docs/SPEC.md` の見出し。行は、その時点のもの。始める前に、今のコードで確かめ直す
- 進め方: Robustive-ts の `CLAUDE.md` に従う。**この文書は、提案と、仕様の案。** 4 節の「決める点」を、ユーザーに確かめてから、SPEC に書き、実装に入る。3 節は案であり、決定ではない

## 1. 提案すること

**委譲（`IScenarioDelegate`）を包む、土台のクラス `ScenarioDelegateWrapper` を、Robustive-ts に足す。** 中の委譲へ、`next`、`authorize`、`complete` を、そのまま回すだけのクラス。利用側は、継いで、足したい所だけ上書きする。

ユーザーの考え（2026-12-16）: Java 版に `ScenarioDelegateWrapper` を足す。TS 向けにも、同じ機能の追加を、提案する。名前は、2 つの言語で通じるように、ユーザーが決めた（Java の慣習の `Forwarding…` ではなく、`…Wrapper`）。

足すだけで、今ある型と動きは、変えない（マイナー版）。

## 2. 背景

### 2.1 何のための型か

「全部のユースケースに、同じ処理を 1 つ足したい」（完了のログ、計測など）とき、振る舞いを 1 つずつ直すのではなく、外から包む。`usecaseFrom` の `delegateProvider`（1.3.0）と組むと、1 か所で、全部に付けられる。

```ts
// 使う側（案）
class Logging<Z extends Scenes, Directive> extends ScenarioDelegateWrapper<Z, Directive> {
    complete<A extends IActor<NOCARE>, R extends DomainRequirements, D extends keyof R, U extends keyof R[D]>(withResult: InteractResult<R, D, U, A, Z, Directive>): void {
        super.complete(withResult);
        log(withResult);                                   // 足したいのは、ここだけ
    }
}

const wrapped: DelegateProvider<Requirements> = (domain, usecase) => new Logging(delegates(domain, usecase));
R.usecaseFrom(domain, usecase, course, scene, body, id, wrapped);
```

### 2.2 手で包むと、何が危ないか（読んで確かめたこと）

`IScenarioDelegate` は、3 つのメソッドが、どれも「無くてもよい」。無いときの動きは、`Scenario` が持っている（`src/usecase.ts` の 228 行めから）。

```ts
export interface IScenarioDelegate<Z extends Scenes, Directive = null> {
    next?…; authorize?…; complete?…;
}
// Scenario の中
//   delegate.next が無い      → Promise.reject(new Error())
//   delegate.authorize が無い → true（1.2.0 から。前は、例外で止まっていた。SPEC の「利用者への影響」）
//   delegate.complete が無い  → 何もしない
```

手で包むと、次の穴に、コンパイルを通ったまま、落ちる。

| 書き方 | 起きること |
| --- | --- |
| `{ ...inner, complete }` と書く | 中の委譲がクラスで書かれていると、メソッドはプロトタイプにあるので、写らない。`next` が消えて、全部が失敗になる。`authorize` が消えて、権限の確かめが、いつも通る |
| 包む側で、`authorize` を書き忘れる | 権限の確かめが、いつも通る |
| 包む側で、`authorize` を必ず書いて、`inner.authorize!(…)` と回す | 中に `authorize` が無いと、実行時に落ちる。「無いときは true」を、利用側が自分で書くことになる |
| 「無いときの動き」を、利用側が写す | Robustive-ts が、その動きを変えたとき（1.2.0 で、`authorize` が、そうだった）、利用側の写しが、古いまま残る |

2 行めと 4 行めが、重い。**包む委譲を足しただけで、権限の確かめが、黙って外れる。**

### 2.3 Java 版が入れたもの

```java
// io.github.robustive
public abstract class ScenarioDelegateWrapper<S extends Scene, D> implements ScenarioDelegate<S, D> {
  protected ScenarioDelegateWrapper(ScenarioDelegate<S, D> wrapped);   // null は断る
  // next、entry、authorize、complete を、そのまま中へ回す。継いだ側が、足したい所だけ上書きする
}
```

Java の委譲には、`entry`（生の値を、型の付いたシーンに直す、最初の 1 歩）がある。Robustive-ts には無いので、TS の側は 3 つ。

### 2.4 要るかどうかの、正直な見立て

- 読んだ利用側（prototype-boilerplate の `src/implementation/backend/backendScenarioDelegate.ts`）は、**包んでいない**。全部のユースケースで、同じ 1 つの委譲のクラスを使い、完了のログは、そのクラスの `complete`（`super.complete(withResult)` を呼ぶ）に書いている。この形なら、包む土台は、要らない。
- 要るのは、ユースケースごとに、別の委譲のクラスを持つ形（`delegateProvider` で、名前から委譲を作る形）で、全部に同じ処理を足したいとき。Java の試作（robustive-java-poc）は、この形で、手で包んでいる。
- TS の側で、今、手で包んでいる利用側は、見つけていない（prototype-boilerplate を読んだだけ。Inspector は、読んでいない）。

**「今、困っている所がある」ではなく、「`delegateProvider` を入れたので、包む人が出たときに、穴に落ちないようにしておく」提案。**

## 3. 仕様の案

```ts
export class ScenarioDelegateWrapper<Z extends Scenes, Directive = null> implements IScenarioDelegate<Z, Directive> {
    constructor(wrapped: IScenarioDelegate<Z, Directive>);

    next<A extends IActor<NOCARE>, S extends Scenario<Z, Directive>>(to: Context<Z, Directive>, actor: A, scenario: S): Promise<Context<Z, Directive>>;
    authorize<A extends IActor<NOCARE>, R extends DomainRequirements, D extends StringKeyof<R>, U extends StringKeyof<R[D]>>(actor: A, domain: D, usecase: U): boolean;
    complete<A extends IActor<NOCARE>, R extends DomainRequirements, D extends keyof R, U extends keyof R[D]>(withResult: InteractResult<R, D, U, A, Z, Directive>): void;
}
```

- 3 つとも、中の委譲に、そのメソッドがあれば、引数をそのまま渡して呼び、結果をそのまま返す。
- 中の委譲に、そのメソッドが無ければ、`Scenario` が、委譲にメソッドが無いときにする動きと、**同じ**にする（`next` は、退けられた Promise。`authorize` は true。`complete` は、何もしない）。同じ動きを、2 か所に書かない（`Scenario` と、同じ関数か、同じ定数から引く）。
- 中の委譲の `this` を、保つ（`this.wrapped.next(…)` の形で呼ぶ。メソッドを取り出して呼ばない）。
- `src/index.ts` から、値として出す。
- `IScenarioDelegate` にメソッドを足すときは、同じコミットで、このクラスにも、中へ回す実装を足す（試験で、漏れを落とす）。

## 4. 決める点（ユーザーに確かめる）

1. **入れるか。** 2.4 節の見立てを見て。入れないなら、README に、手で包むときの注意（2.2 節の表）を書くだけ、という手もある。
2. **クラスか、関数か。** 案は、Java と同じ、継ぐためのクラス。TS では、`wrapDelegate(inner, { complete })` のような関数のほうが、書きやすいかもしれない（上書きしたメソッドの中で、中の委譲を呼ぶ手段を、どう渡すかを、決める要がある）。
3. **中の委譲を、継いだ側に見せるか。** 案は、見せない（`super.…` で足りる）。Java 版も、見せていない。
4. **版。** 足すだけなので、1.4.0（マイナー）。

## 5. 試験の案

- 何も上書きしないものは、3 つのメソッドで、引数を、同じもののまま中へ渡し、中の結果を、そのまま返す。
- 中の委譲に `authorize` が無いとき、true。`next` が無いとき、退けられた Promise。`complete` が無いとき、投げない。`Scenario` に、その委譲を直に持たせたときと、同じ結果。
- 中の `authorize` が false なら、包んだものも false（権限の確かめが、外れない）。
- 中の委譲がクラスで書かれていて、メソッドがプロトタイプにあっても、回る。メソッドの中の `this` が、中の委譲のまま。
- `complete` だけ上書きして、`usecaseFrom` の `delegateProvider` で包んで流すと、もとの委譲と同じ結果で、中の `complete` と、足した処理が、1 回ずつ、この順で呼ばれる。成功のときと、権限が無いときの両方。
- 型の試験: 2.1 節の形（`delegateProvider` を、型の引数つきのクラスで包む）が、キャスト無しで、コンパイルできる。
- 壊してみる: `authorize` を、中へ回さずに true を返すようにして、落ちることを見る。`IScenarioDelegate` にメソッドを足したとき、回し忘れると落ちる試験を、1 つ置く。

## 6. 確かめていないこと

- 2.1 節と 3 節のコードは、コンパイルしていない（読んだ型から、書いた案）。特に、`DelegateProvider<R>`（ドメインとユースケースについて、型の引数つきの関数）を、型の引数つきのクラスで包む所が、キャスト無しで通るか。
- Inspector など、ほかの利用側が、今、委譲を手で包んでいるか。

## 7. 知らせてほしいこと

- 入れたか、入れなかったか。入れたなら、名前と形（Java の側の文書の「Robustive-ts と変えている所」を、合わせて直す）。
