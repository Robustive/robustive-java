# 頼み: `recursiveWrapper` が、`recursive` を、ちょうど 1 回呼ぶことを確かめる（robustive-ts 向け）

最終更新: 2026-12-23（追記: Robustive-ts 1.5.0 が npm に公開された）

- 宛先: robustive-ts（`@robustive/robustive-ts`。1.5.0 のブランチ `feature/authorizations`）
- 出どころ: robustive-java（SPEC の D-46。ユーザーの決定。2026-12-21）
- この文書は、頼み。入れるか、形をどうするかは、そちらの SPEC と、ユーザーの決めに従う

## 1. 頼むこと

`usecase.interactedBy(actor, recursiveWrapper)` で、包む側（`recursiveWrapper`）が、渡された `recursive` を、

- 1 回も呼ばずに戻った
- 2 回以上呼んだ

とき、黙って通さず、返す `Promise` を reject にする。`recursiveWrapper` を与えない形は、中で 1 回呼ぶので、当たらない。

## 2. 今の動き（`src/usecase.ts`、`dc1dd81` で読んだ）

```ts
if (recursiveWrapper) {
    return recursiveWrapper(execRecursion);     // そのまま渡している
} else {
    return execRecursion();
}
```

| 包む側がしたこと | 今の動き |
| --- | --- |
| 呼ばなかった | 流れない。`complete` も呼ばれない。包む側が返したものが、結果になる |
| 2 回呼んだ | `execRecursion` が 2 回走る。`complete` が 2 回。`scenario` の配列を、2 つの流れが共有する（同時に呼ぶと、同じ配列に、両方が書く） |

## 3. 形の案（こちらで、流してはいない）

```ts
if (recursiveWrapper) {
    let called = false;
    const once = () => {
        if (called) {
            return Promise.reject(new Error("recursive was called more than once."));
        }
        called = true;
        return execRecursion();
    };
    return recursiveWrapper(once).then((result) => {
        if (!called) {
            throw new Error("recursive was not called.");
        }
        return result;
    });
} else {
    return execRecursion();
}
```

## 4. Java の側で決めたこと（D-46。揃えるなら）

- 2 回めは、`recursive` の中で出す（包む側の中で失敗になるので、包む側の後始末（トランザクションの巻き戻しなど）を通る）。
- 0 回は、包む側が戻ったあとに出す。`complete` は、呼ばない。
- どちらも、失敗の結果（`InteractResult.failure`）ではなく、例外（reject）で出す。振る舞いの失敗ではなく、呼ぶ側の書き間違いなので。
- 包む側が、`recursive` の結果とは別のものを返すことは、止めない。
- Java の実装と試験: ブランチ `feature/restructure`（手元では `../robustive-java-restructure`。`79139c9`）の `Usecase.java`（`Run.interact`）、`RecursiveWrapperTest.java`。

## 5. 気をつける所、確かめていない所

- 動きが変わる（今まで黙って通っていた書き方が、reject になる）。1.5.0 は未公開なので、そこに入れられる見込み。
- inspector の使い方（`interactedBy(actor, (recursive) => transaction.runWithAutoClose(…, recursive))`）は、1 回だけ呼ぶ形に見える。ただ、`runWithAutoClose` の中身が、条件によって `recursive` を呼ばない作りでないかは、**確かめていない**。prototype-boilerplate も、数えていない。
- 包む側が、`recursive()` を呼んだが、待たずに戻る書き方は、この確かめでは、見つけられない。
- `progress` には、包む引数が無いので、関係しない。

## 6. 先方の返事（2026-12-21）

入った。robustive-ts の SPEC の D-26、コミット `ebc0afc`（ブランチ `feature/authorizations`。手元のみ。未公開の 1.5.0）。試験は `test/interactedByGuards.test.ts`。形は、こちらの D-46 と同じ（2 回め以降は、その場で reject。1 回も呼ばなければ、包む側が戻ったあとに reject。`complete` は呼ばない。`Error` の reject で、専用の class は無い。別の結果を返すことは、止めない）。inspector の `runWithAutoClose` は、渡された関数を、必ず 1 回呼ぶ作りだった（先方が読んだ）。prototype-boilerplate は、包む引数を使っていない。

**追記（2026-12-23）**: Robustive-ts 1.5.0 が、npm に公開された（タグ `v1.5.0`、master の `47c1495`。先方の知らせ。npm の版と、タグは、こちらで確かめた）。この頼みは、その版に入っている（先方の SPEC の D-26、D-27）。
