# 返事: 試作からの提案への答え（robustive-java-poc 向け）

最終更新: 2026-12-17（試作から、合わせ終えた、と知らせが来た。頭に、結果を書いた）

> **済み。** 中身は、セッションの間の知らせで伝えた。試作は、5 か所を書き換えた（試作のブランチ `use-robustive-java` の `e29e9ab`。完了のログは、4 節の (1) の形）。試作の検査が通った、は先方の知らせで、こちらでは流していない。`scaffold` の `R` への切り替えは、まだ（試しに 1 回流して通った、とのこと。枠のシーンのメソッドのアクターの型は、試作と robustive-harness-ts の間の決め待ち）。

- 宛先: robustive-java-poc のリポジトリで作業する人、エージェント
- 出どころ: robustive-java（**まだ push も公開もしていない**）
- もとの文書: 試作の `docs/handoff/to-robustive-java.md`（写しは [from-robustive-java-poc-proposals.md](./from-robustive-java-poc-proposals.md)）
- この文書の中身は、名前から引く口を消したコミット（T-1.14）の時点のコードに合わせてある。正は、このリポジトリの今のコード
- 正: このリポジトリの `docs/SPEC.md`（D-15〜D-20）

## 1. 答え

| 提案 | 答え | 決定 |
| --- | --- | --- |
| 1. 委譲が、プロダクトのアクターの型で受ける | **見送る** | D-16 |
| 2. 型の付いた「入口から始める」口 | **入れた。** 名前は `UsecaseFactory#usecaseFrom(course, sceneName, raw)` | D-17 |
| 3. 包む委譲の見本と、土台のクラス | **入れた。** 名前は `ScenarioDelegateWrapper` | D-18 |
| 4 節の `.dockerignore` | **置いた**（`build/` と `.gradle/`。`.git` は、入れていない） | — |
| （提案には無い）ライブラリの、名前から引く口 | **消した。** `Robustive#usecaseFrom` の 2 つと、`DelegateProvider` | D-20 |

**最後の行で、試作の今のコードは、コンパイルできなくなる。** 書き換える所は、5 か所（3 節と 4 節）。提案 2 と 3 で、型の残る道ができたので、型の消える道を、公開の前に無くした。

## 2. 提案 1（見送り）の理由

- 名前から作る口（今は、生成物の `R` の `usecaseFrom`）が返す `Usecase<?, ResponseDirective>` では、シーンの型と並んで、アクターの型も `?` になり、`interactedBy` に、何も渡せなくなる。試作の製品のコードが通る道（Usecase API）では、守りが増えない。
- robustive-harness-ts の本物の雛形が、`Actor` のまま受ける形で、もう作られている。
- Robustive-ts も、アクターの型を、クラスに持たせていない。

今の形（枠が、1 か所で、プロダクトのアクターに狭める）のままで。

## 3. 提案 2: `UsecaseFactory#usecaseFrom`

```java
// io.github.robustive.Robustive.UsecaseFactory<S, D>
public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);
```

- 最初の 1 歩で、委譲の `entry`。コースとシーンの名前は、流したときに確かめる。`Usecase<S, D>` が返るので、型の付いた委譲を `set` できる。
- 提案書の名前（`startingFromEntry`）とは、違う（ユーザーが決めた）。

試作の試験の道具 3 か所（`Flows`、`EntryRuns`、`TransactionAcrossScenesPostgresTest`）は、こう書き換える（今の口は、消した。未検査のキャストも、要らなくなる）。

```java
// 今（コンパイルできなくなる）
typed(robustive.usecaseFrom(domain, usecase, course, sceneName, raw, (d, u) -> behavior).orElseThrow().withId(RUN_ID).interactedBy(actor));
// 後
factory.usecaseFrom(course, sceneName, raw).set(behavior).withId(RUN_ID).interactedBy(actor);   // InteractResult<S, ResponseDirective>
```

あわせて、robustive-harness-ts に頼んで、`scaffold` が作る `R` に、型の付いた `usecaseFrom` が入った（先方の `cbb9472`。写し: [from-robustive-harness-ts-typed-usecase-from.md](./from-robustive-harness-ts-typed-usecase-from.md)）。

```java
// 生成物の R
public Optional<Usecase<?, ResponseDirective>> usecaseFrom(
    String domain, String usecase, String course, String sceneName, RawValues raw, R.Delegates delegates);
```

- 指示の型が残るので、Usecase API の、指示の `instanceof` は、要らなくなる。
- **ライブラリの `Robustive#usecaseFrom`（2 つ）と `DelegateProvider` は、消した**（D-20）。名前（文字）から引く口は、生成物の `R` の、上の 1 つだけ。`R.Delegates` は、ただの record（`delegateFor` は無い）。
- 試作の `UsecaseApiEndpoint` は、`options.robustive().usecaseFrom(…, options.completion().around(options.delegates(), started))` を、`R` の `usecaseFrom(…, delegates)` に書き換える（完了のログは、4 節）。
- 試作の手で書いた `R`（`R.Delegates implements DelegateProvider`）は、`scaffold` の `R` に切り替えるか、同じ形（`switch` で振り分けて、`factory.usecaseFrom(…).set(…)`）に書き換える。手本は、こちらの `examples/consumer/src/main/java/example/R.java`。

## 4. 提案 3: `ScenarioDelegateWrapper`

```java
// io.github.robustive
public abstract class ScenarioDelegateWrapper<S extends Scene, D> implements ScenarioDelegate<S, D> {
  protected ScenarioDelegateWrapper(ScenarioDelegate<S, D> wrapped);   // null は断る
  // next、entry、authorize、complete を、そのまま中へ回す。継いで、足したい所だけ上書きする
}
```

試作の `CompletionLog` の、中へ回す 3 つのメソッドは、消せる。

```java
private static final class Logging<S extends Scene, D> extends ScenarioDelegateWrapper<S, D> {
  Logging(ScenarioDelegate<S, D> inner, …) { super(inner); … }
  @Override public void complete(InteractResult<S, D> result) {
    super.complete(result);
    line(result, started).ifPresent(sink);
  }
}
```

- ライブラリが持つ理由: `entry`、`authorize`、`complete` には、既定の実装がある。手で包んで、回し忘れても、コンパイルが通る（`authorize` を忘れると、権限の確かめが、いつも通る）。ライブラリが、`ScenarioDelegate` にメソッドを足すときは、このクラスも、同じコミットで直す。
- Robustive-ts にも、同じ名前の型が入った（1.4.0。npm に公開済み）。

**気をつける所: 全部のユースケースを、1 か所で包む書き方が、無くなった。** 試作の今の形（`DelegateProvider` を包む `CompletionLog#around`）は、`DelegateProvider` を消したので、書けない。書ける形は、2 つ。

```java
// (1) 委譲を包まない。interactedBy の戻りの結果で、同じ 1 行を出す（呼ぶ所は、UsecaseApiEndpoint の 1 か所）
InteractResult<?, ResponseDirective> result =
    options.scope().runWithAutoClose(() -> {
      var r = usecase.interactedBy(actor);
      CompletionLog.line(r, started).ifPresent(sink);   // line は、今も、結果と始め方だけを受ける
      return r;
    });

// (2) Supplier を、ユースケースごとに、ScenarioDelegateWrapper で包む（包み忘れても、コンパイルは通る）
new R.Delegates(new R.Delegates.Messaging(
    () -> new Logging<>(new ListConversationsBehavior(deps), started),
    () -> new Logging<>(new PostMessageBehavior(deps), started)));
```

- こちらの勧めは (1)。`complete(result)` に渡る結果と、`interactedBy` が返す結果は、同じもの（ライブラリは、結果を作り、`complete` を 1 回呼んでから、それを返す）。
- (1) は、試作のコードを読んで書いた形で、試作では流していない。`complete` と違うのは、呼ばれる時（`interactedBy` が返ったあと）と、`interactedBy` が例外で抜けたとき（`complete` が投げた、`Error`）に、行が出ないこと。
- 「1 か所で、型の付いたまま、全部の委譲を包む」口（`DelegateWrapping` と、生成物の `R.Delegates#wrappedBy`）は、案としてはあるが、足していない。(1) でも (2) でも書けない場面（`next` の前後や `authorize` に、全ユースケースで割り込む）が出たら、知らせてほしい。
- 見本: `examples/consumer/src/main/java/example/CompletionRecorder.java`（(2) の形）と、`Main.java`。

## 5. 3 節（生成物の形）について

- **3.1 節（コースの型が、シーンを作る所）**: ライブラリは、どちらの形でも動く。robustive-harness-ts の本物の雛形は、値を受ける形（`R.lending.borrowBook.basics.<シーン>(値)`）。試作の「シーンを引数で受ける」形とは、違う。どちらに揃えるかは、試作と robustive-harness-ts の間で決める（robustive-d が、生成物を読む対象から外すか、の話）。
- **3.2 節**: ライブラリに、足すものは無い。`Requirements` と `Delegates` は、本物の雛形では、**ドメインごとに入れ子**に決まった（D-15。`new R.Delegates(new R.Delegates.Messaging(() -> …))`）。`Delegates` に、`delegateFor` は無い（D-19。名前の振り分けは、`R` の `usecaseFrom` が持つ。試作が、試験で落としていた「足し忘れ」は、生成物なので、起きない）。こちらの見本も、その形に直した。試作が `scaffold` に切り替えるときは、その形になる。
- 場所の文字の形は、ライブラリの形（`Usecase.pathOf`／`entryPathOf` の出力）に決まった（D-15）。

## 6. 確かめたこと、確かめていないこと

- **確かめた**: こちらの試験（根 120 件、見本 15 件。失敗 0、飛ばし 0）。
- **確かめていない**: 試作の側で、3 節と 4 節の書き換えをして、試作の試験が通ること（試作は、読むだけで、直していない）。4 節の (1) の形。

## 7. 知らせてほしいこと

- 3 節と 4 節の書き換えで、困った所（特に、名前から引く口を消したことで、書けなくなったもの）。
- `ScenarioDelegateWrapper` に、足りない口（今は、中の委譲を取り出す口を、置いていない）。
