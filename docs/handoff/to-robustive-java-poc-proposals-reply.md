# 返事: 試作からの提案への答え（robustive-java-poc 向け）

最終更新: 2026-12-16（雛形の `R` が、型の付いた `usecaseFrom` を持ち、`R.Delegates` が `DelegateProvider` でなくなったのに合わせて、3〜5 節を直した。D-19）

- 宛先: robustive-java-poc のリポジトリで作業する人、エージェント
- 出どころ: robustive-java（**まだ push も公開もしていない**）
- もとの文書: 試作の `docs/handoff/to-robustive-java.md`（写しは [from-robustive-java-poc-proposals.md](./from-robustive-java-poc-proposals.md)）
- この文書の中身は、見本を新しい雛形に合わせたコミット（T-1.13）の時点のコードに合わせてある。正は、このリポジトリの今のコード
- 正: このリポジトリの `docs/SPEC.md`（D-15〜D-18）

## 1. 答え

| 提案 | 答え | 決定 |
| --- | --- | --- |
| 1. 委譲が、プロダクトのアクターの型で受ける | **見送る** | D-16 |
| 2. 型の付いた「入口から始める」口 | **入れた。** 名前は `UsecaseFactory#usecaseFrom(course, sceneName, raw)` | D-17 |
| 3. 包む委譲の見本と、土台のクラス | **入れた。** 名前は `ScenarioDelegateWrapper` | D-18 |
| 4 節の `.dockerignore` | **置いた**（`build/` と `.gradle/`。`.git` は、入れていない） | — |

どれも、足しただけ。試作の今のコードは、そのままコンパイルできる。

## 2. 提案 1（見送り）の理由

- 名前から作る口（`Robustive#usecaseFrom`）が返す `Usecase` では、アクターの型が `?` になり、`interactedBy` に、何も渡せなくなる。試作の製品のコードが通る道（Usecase API）では、守りが増えない。
- robustive-harness-ts の本物の雛形が、`Actor` のまま受ける形で、もう作られている。
- Robustive-ts も、アクターの型を、クラスに持たせていない。

今の形（枠が、1 か所で、プロダクトのアクターに狭める）のままで。

## 3. 提案 2: `UsecaseFactory#usecaseFrom`

```java
// io.github.robustive.Robustive.UsecaseFactory<S, D>
public Usecase<S, D> usecaseFrom(String course, String sceneName, RawValues raw);
```

- 動きは、`Robustive#usecaseFrom` で作ったものと同じ（最初の 1 歩で、委譲の `entry`。コースとシーンの名前は、流したときに確かめる）。違いは、型が残ること。
- 提案書の名前（`startingFromEntry`）とは、違う。ユーザーが、`Robustive#usecaseFrom` と揃えた。

試作の試験の道具 3 か所（`Flows`、`EntryRuns`、`TransactionAcrossScenesPostgresTest`）の、未検査のキャストは、こう消せる。

```java
// 今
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
- **`R.Delegates` は、`DelegateProvider` を実装しなくなった**（`delegateFor` は無い。ただの record）。ライブラリの口（`Robustive#usecaseFrom(…, DelegateProvider)`）には、渡せない。ライブラリの口は、ラムダか、手で書いた `DelegateProvider` を渡す口として、残っている（委譲の型は、確かめない）。
- 同じ名前の口が 2 つ並ぶので、6 つめの引数に、素の `null` を書くと、コンパイルの誤りになる（どちらの口か、決まらない）。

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
- Robustive-ts にも、同じ名前の型が入った（1.4.0 の予定。未公開）。

**気をつける所: 全部のユースケースを、1 か所で包む書き方が、変わる。** 試作の今の形（`DelegateProvider` を包む `CompletionLog#around`）は、`R.Delegates` が `DelegateProvider` でなくなるので、`scaffold` の `R.Delegates` には、そのまま使えない。今、書ける形は、2 つ。

```java
// (1) 型の付いた口。Supplier を、ユースケースごとに包む（包み忘れても、コンパイルは通る）
new R.Delegates(new R.Delegates.Messaging(
    () -> logging(new ListConversationsBehavior(deps), started),
    () -> logging(new PostMessageBehavior(deps), started)));

// (2) ライブラリの口。手で書いた DelegateProvider を、1 か所で包む（今の試作の形。指示の型は、残らない）
DelegateProvider wrapped = (domain, usecase) -> logging(provider.delegateFor(domain, usecase), started);
```

1 か所で、型の付いたまま包む口（生成物の `R.Delegates` に、全部の `Supplier` を包んだものを返すメソッドを作る）を足すかは、まだ決まっていない（こちらのユーザーに、確かめている）。決まったら、知らせる。

- 見本: `examples/consumer/src/main/java/example/CompletionRecorder.java`（(1) の形）と、`Main.java` の (5)。

## 5. 3 節（生成物の形）について

- **3.1 節（コースの型が、シーンを作る所）**: ライブラリは、どちらの形でも動く。robustive-harness-ts の本物の雛形は、値を受ける形（`R.lending.borrowBook.basics.<シーン>(値)`）。試作の「シーンを引数で受ける」形とは、違う。どちらに揃えるかは、試作と robustive-harness-ts の間で決める（robustive-d が、生成物を読む対象から外すか、の話）。
- **3.2 節**: ライブラリに、足すものは無い。`Requirements` と `Delegates` は、本物の雛形では、**ドメインごとに入れ子**に決まった（D-15。`new R.Delegates(new R.Delegates.Messaging(() -> …))`）。`Delegates` に、`delegateFor` は無い（D-19。名前の振り分けは、`R` の `usecaseFrom` が持つ。試作が、試験で落としていた「足し忘れ」は、生成物なので、起きない）。こちらの見本も、その形に直した。試作が `scaffold` に切り替えるときは、その形になる。
- 場所の文字の形は、ライブラリの形（`Usecase.pathOf`／`entryPathOf` の出力）に決まった（D-15）。

## 6. 確かめたこと、確かめていないこと

- **確かめた**: こちらの試験（根 136 件、見本 16 件。失敗 0、飛ばし 0）。
- **確かめていない**: 試作の側で、3 節と 4 節の書き換えをして、試作の試験が通ること（試作は、読むだけで、直していない）。提案書の「Robustive-ts と見比べた」のは 1.2.0。こちらが揃えた先は 1.3.0（`usecaseFrom` と `delegateProvider`）。

## 7. 知らせてほしいこと

- 3 節と 4 節の書き換えで、困った所。
- `ScenarioDelegateWrapper` に、足りない口（今は、中の委譲を取り出す口を、置いていない）。
