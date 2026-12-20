# 頼み: 終わった `Usecase` を、もう 1 回 `interactedBy` で流したら、誤りにする（robustive-ts 向け）

最終更新: 2026-12-21（初版）

- 宛先: robustive-ts（`@robustive/robustive-ts`。1.5.0 のブランチ `feature/authorizations`）
- 出どころ: robustive-java（SPEC の D-47。ユーザーの決定。2026-12-21）。**ユーザーが、TS 版でも変えたい、と言っている**
- 形と文言は、そちらの SPEC と、ユーザーの決めに従う

## 1. 頼むこと

流して、終わりのシーン（`course === "goals"` か、`directive` つき）に着いた `Usecase` に、もう 1 回 `interactedBy` を呼んだら、黙って通さず、返す `Promise` を reject にする。`complete` は、呼ばない。`recursiveWrapper` も、呼ばない。

## 2. 今の動き（`src/usecase.ts`、`dc1dd81` で読んだ）

2 回めの `interactedBy` は、`currentContext`（終わりのシーン）から始まる。`recursive` が、出口の条件ですぐ返り、成功の結果（`performedScenario` は、そのシーン 1 つ）ができて、`complete` が、もう 1 回呼ばれる。権限の表は、もう進んでいるので、引かない。振る舞いの `authorize` は、呼ばれる。

## 3. Java の側で決めて、入れた形（D-47。揃えるなら）

- 「終わった」は、**流して**（`interactedBy` の成功か、`progress`）、終わりのシーンに着いたこと。印を、`Usecase` が持つ。
- **作ったばかりで、まだ流していない `Usecase` は、始めのシーンが終わりのシーン（`R.d.u.goals.シーン(値)`）でも、1 回は流せる。**「今のコンテキストが、終わりのシーンか」だけで判定すると、これまで投げてしまう（Java では、初めにそう書いて、試験が 5 件落ちた）。TS では、`progressedStore` と合わせて見るか、別の印が要る見込み。
- 断られて、`unauthorized` のゴールで終わったものも、終わったもの。
- 途中で失敗したもの（終わりのシーンに着いていない）は、今までどおり、着いた所から続けられる。
- `progress` で終わりのシーンに着いたあとの `interactedBy` も、誤り。`progress` を、終わりのシーンで呼んだときの扱いは、そちらの今の形のまま（Java は、`IllegalStateException`。D-42）。
- 誤りは、失敗の結果ではなく、例外（reject）で出す。権限の確かめより、先。
- 始めから流し直したいときは、作り直す（Java は、`withId` の写しが、始めからになる）。
- Java の実装と試験: ブランチ `feature/restructure`（手元では `../robustive-java-restructure`。`216cfdc`）の `Usecase.java`（印 `finished`）、`UsecaseTest.java`（「終わった Usecase…」の試験）。

## 4. 合わせて知らせること（頼みではない）

- D-48: Java は、振る舞いの `authorize` を、`progress`／`interactedBy` を呼ぶたびに確かめ、権限の表は、まだ進んでいないときだけ引く形に、揃えた（そちらの `_authorize` と同じ。渡す名前は、今のコンテキストのコースとシーン）。
- 先の頼み（`recursiveWrapper` が `recursive` を、ちょうど 1 回呼ぶ確かめ）: [to-robustive-ts-recursive-wrapper-once.md](./to-robustive-ts-recursive-wrapper-once.md)。

## 5. 確かめていない所

- inspector と prototype-boilerplate に、同じ `Usecase` を 2 回流している所が無いか（prototype-boilerplate の `trigger` は、呼ぶたびに `R.….シーン(値)` で作る形に見える。全部は、数えていない）。
