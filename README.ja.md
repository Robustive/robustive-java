# robustive-java

[English](README.md)

robustive-java は、Robustive フレームワークの Java の実行の仕組みです。コードで書いたユースケースのシナリオを、シーンごとに流す、小さなライブラリです。JDK だけに依ります。

[Robustive-ts](https://github.com/Robustive/robustive-ts) の Java 版です。Robustive-ts でできることは、こちらでもできます。形は、Java で単純にできる所は、単純にしています。

> `1.0.0` までは、版の 2 桁目が上がるときに、公開の型が壊れることがあります。

## 要るもの

- Java 25 以上

## 入れ方

Gradle（Kotlin DSL）:

```kotlin
dependencies {
  implementation("io.github.robustive:robustive-java:0.1.0")
}
```

Maven:

```xml
<dependency>
  <groupId>io.github.robustive</groupId>
  <artifactId>robustive-java</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Robustive の構成

robustive-java は、組み合わせて使う 3 つのうちの 1 つです。

| 名前 | 役割 |
|---|---|
| [Robustive-ts](https://github.com/Robustive/robustive-ts) | TypeScript の実行の仕組み。シナリオは、ここで **Scenes の定義**（`const XxxScenes = { basics: …, alternatives: …, goals: … } satisfies Scenes`）として書きます。 |
| [robustive-harness-ts](https://github.com/Robustive/robustive-harness-ts) | Scenes の定義を読む CLI（命令は `robustive`。npm のパッケージは `@robustive/robustive-harness-ts`）。定義からロバストネス図を作り、図を定義とコードに照らして確かめ（`check`）、コードの骨組みを作ります（`scaffold`）。 |
| robustive-java（このライブラリ） | Java の実行の仕組み。同じシナリオを、Java のバックエンドで流します。 |

TypeScript で書いた Scenes の定義が、シナリオのただ 1 つの出どころです。バックエンドが Java のとき（robustive-harness-ts の設定で `code.backend: "java"`）、その `scaffold` が、シーンの名前と、シーンをこのライブラリにつなぐ Java のコードを作ります。シナリオを、Java でもう一度書くことはありません。

robustive-harness-ts を使わずに、そのコードを手で書いて、このライブラリを使うこともできます。形は、[`examples/consumer`](./examples/consumer) のとおりです。

## 使い方

シナリオは、3 つのコース（`basics`、`alternatives`、`goals`）に分かれたシーンの集まりです。ユースケースは、あるシーンから始まり、次のシーンを振る舞いに尋ねることを繰り返して、`goals` のシーン（または、指示の付いたシーン）に着いたら止まります。

ライブラリのまわりのコードは、2 つに分かれます。

- **生成されるコード** — 名前の入れ物（`R`）、ユースケースごとのシーン、だれがどこから始められるかの表（`<Usecase>Authorizer`）、シーンを振る舞いにつなぐクラス（`<Usecase>Delegate`）。robustive-harness-ts の `scaffold` が、Scenes の定義から作ります。
- **手で書くコード** — シーンごとの振る舞い（`<Usecase>Behavior`）と、要求ごとにユースケースを流す所。

ユースケースを流すコードは、次の形です（[`examples/consumer`](./examples/consumer) から）。

```java
// 振る舞いの表を、いちど組む。
DelegateMap delegateMap = BehaviorDelegates.of(deps);
delegateMap.requireAll(R.FACTORIES); // 振る舞いの無いユースケースがあれば、起動のときに落ちる

// コンパイルのときに分かっているシーンから始める。
var usecase = R.Messaging.ListConversations.Basics.システムは参加している会話の一覧を取得する();
InteractResult<ListConversations, ResponseDirective> result =
    usecase.set(delegateMap.get(usecase)).interactedBy(actor);

// または、外から来た名前と生の値（HTTP の要求など）から始める。
// 知らない名前のときは、空の Optional が返る。
R.FACTORIES
    .usecaseFrom(domain, usecaseName, course, sceneName, raw)
    .map(found -> found.set(delegateMap.get(found)).interactedBy(actor));
```

結果は、`Success`（通ったシーンの並びと、最後のシーン）か、理由の付いた `Failure` です。

```java
switch (result) {
  case InteractResult.Success<?, ?> success -> { /* success.lastSceneContext() */ }
  case InteractResult.Failure<?, ?> failure -> {
    switch (failure.reason()) {
      case FailureReason.NotAuthorized r -> { /* このアクターは、ここから始められない */ }
      case FailureReason.NoSuchScene r -> { /* その入口は無い */ }
      case FailureReason.NotRunHere r -> { /* このシーンは、こちらの側では流さない */ }
      case FailureReason.NotImplementedYet r -> { /* 振る舞いが、まだ骨組みのまま */ }
      case FailureReason.BehaviorThrew r -> { /* 振る舞いが例外を投げた */ }
      case FailureReason.StepLimitExceeded r -> { /* 歩数が多すぎる（既定は 100） */ }
    }
  }
}
```

`interactedByAsync(actor)` は、同じ流れを仮想スレッドで流し、`CompletableFuture` を返します。

## 見本

[`examples/consumer`](./examples/consumer) は、このライブラリを依存として読む、別の Gradle のプロジェクトです。`scaffold` が作る形のコードで、ユースケースを 1 つ流します。

```bash
./gradlew --no-watch-fs -p examples/consumer run
```

## 文書

- [`docs/SPEC.md`](./docs/SPEC.md) — 仕様と決定
- [`docs/specifications/robustive-flow.md`](./docs/specifications/robustive-flow.md) — 公開の型と流れ（Robustive-ts との比べ）

## ビルド

`JAVA_HOME` で JDK 25 を指します。Gradle は、JDK を取りに行きません。

```bash
./gradlew --no-watch-fs check                        # 試験と整形の検査
./gradlew --no-watch-fs -p examples/consumer check   # 見本
```

## ライセンス

[Apache License 2.0](./LICENSE)
