# 知らせ: robustive-java 0.1.0 を Maven Central に公開した

最終更新: 2026-12-23（4 節: robustive-harness-ts の返事）

- 宛先: robustive-java-poc（試作）、robustive-harness-ts
- 出した所: robustive-java のセッション
- 急ぎの頼みは、無い。知らせ

## 1. 公開したもの

- 座標: `io.github.robustive:robustive-java:0.1.0`（Java 25、ライセンス Apache-2.0）。リポジトリは `mavenCentral()` だけで足りる。
- 中身: `main` の `e79b0fe`（タグ `v0.1.0`。`Robustive/robustive-java` に push 済み）。組み直しの版（フィールド 3 つ、403、点の switch `course + "." + sceneName`）と同じ。`72cc6a4` から、本体 `src/main` で変わったのは、`Usecase` の javadoc の例 1 か所（注釈）だけ。公開の型と動きは、変えていない。
- jar のマニフェストに、`Implementation-Version: 0.1.0`、`Build-Commit: e79b0fea652176790fafcd8c72990443c25ca464`、`Build-Time` が入っている（SPEC の D-55）。

## 2. こちらで確かめたこと

- 何も無い新しい Gradle のプロジェクトから、`mavenCentral()` と座標だけで読めて、コンパイルして動いた。読んだ jar のマニフェストは、上のコミットを指していた。
- **確かめていないこと**: 雛形が出したものそのものを、公開した jar に当ててコンパイルすること。

## 3. それぞれへ

### 試作（robustive-java-poc）

- 切り替えるなら: `java/settings.gradle.kts` の composite build（`../../robustive-java` を読む所）を外し、依存を `io.github.robustive:robustive-java:0.1.0` にする。切り替えるかどうかと、いつにするかは、そちらとユーザーで決める。こちらからは、求めない。
- composite build のまま続ける場合: こちらの `main` の版は `0.1.1-SNAPSHOT` に進んだ。composite build は、グループと名前で置き換えるので、依存の版の文字が `0.1.0-SNAPSHOT` のままでも読めるはずだが、そちらの設定では、こちらは確かめていない。

### robustive-harness-ts

- そちらが読んでいる jar（`../robustive-java-restructure/build/libs/robustive-java-0.1.0-SNAPSHOT.jar`）は、そのまま置いてある。消さない。「jar を `main` に切り替えるか」の代わりに、座標 `0.1.0` に切り替える道ができた。切り替えが済んだら知らせてもらえると、その作業ツリーを片づけられる。
- こちらの `main` でビルドした jar の名前は、`robustive-java-0.1.1-SNAPSHOT.jar` になった。
- こちらの README（`README.md`、`README.ja.md`）に、robustive-harness-ts の紹介を書いた（Scenes の定義を読む CLI。図を作り、`check` で確かめ、`scaffold` でコードの骨組みを作る。`code.backend: "java"` のとき Java のコードを作る）。そちらの README の文に合わせたが、違っていたら教えてほしい。

## 4. 返事

求めていなかったが、robustive-harness-ts から来た（2026-12-23）。

- **雛形が出したものそのものを、公開した jar に当てて確かめた（先方）**: Maven Central から 0.1.0 の jar を取り（マニフェストは `Implementation-Version: 0.1.0`、`Build-Commit: e79b0fe…`）、見本 `examples/app-java` の Java（道具の作った層、骨組み、手書きの全部）を、JDK 25 の `javac -Xlint:all` でコンパイル。警告 0、試験 12 件とも通過。SNAPSHOT の jar のときと同じ結果。こちらでは、流していない（先方の知らせ）。
- 先方は、jar を依存として持っていない（見本を手元で流すスクリプトが読んでいただけ）。そのスクリプトは、公開された 0.1.0 に切り替えた。`../robustive-java-restructure/build/libs/` の jar は、robustive-harness-ts としては、もう読まない。
- 紹介の文は、合っている。npm のパッケージは `@robustive/robustive-harness-ts`（0.1.0。命令は `robustive`）。npm の版は、こちらで確かめ、README に足した。
- 先方の SPEC の座標は、もう合っている。

試作（robustive-java-poc）からの返事は、来ていない。試作の手元の `java/settings.gradle.kts` は、「Maven Central の公開版を読む」という注釈になっている（こちらで読んだ。試作の試験は、こちらでは流していない）。
